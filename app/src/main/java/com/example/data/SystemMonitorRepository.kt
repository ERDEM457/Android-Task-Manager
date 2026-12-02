package com.example.data

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.system.Os
import android.system.OsConstants
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.example.model.AppProcessInfo
import com.example.model.BatteryImpactLevel
import com.example.model.CoreFrequencyInfo
import com.example.model.CpuSource
import com.example.model.DeviceHealthMetrics
import com.example.model.ProcessState
import com.example.model.StandbyBucket
import com.example.model.SystemCpuMetrics
import com.example.model.SystemMemoryMetrics
import com.example.model.SystemNetworkMetrics
import com.example.model.SystemSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import kotlin.math.abs

class SystemMonitorRepository(private val context: Context) {

    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    private val networkStatsManager =
        context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
    private val batteryManager =
        context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val powerManager =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val packageManager = context.packageManager

    // Bounded LRU caches to minimize RAM footprint; trimmed on background
    private val appMetaCache = LruCache<String, CachedAppMeta>(META_CACHE_CAPACITY)
    private val iconCache = LruCache<String, ImageBitmap>(ICON_CACHE_CAPACITY)
    private val snapshotMutex = Mutex()
    private val cpuHistory = ArrayDeque<Float>(HISTORY_LIMIT)
    private val ramHistory = ArrayDeque<Float>(HISTORY_LIMIT)
    private val netSpeedHistoryKbps = ArrayDeque<Float>(HISTORY_LIMIT)

    private var prevSystemCpuSample: CpuTickSample? = null
    private var prevProcessTicks = mutableMapOf<Int, Long>()
    private var prevSelfCpuTimeMs: Long? = null
    private var prevSampleWallMs: Long = 0L

    private var prevTotalRxBytes: Long = -1L
    private var prevTotalTxBytes: Long = -1L
    private var prevUidTotalBytes = mutableMapOf<Int, Long>()

    private var cachedPerUidNetwork: Map<Int, UidNetworkTotals> = emptyMap()
    private var cachedDeviceWifiRx: Long = 0L
    private var cachedDeviceWifiTx: Long = 0L
    private var cachedDeviceMobileRx: Long = 0L
    private var cachedDeviceMobileTx: Long = 0L
    private var lastNetworkStatsQueryMs: Long = 0L

    private val clkTck: Long = runCatching {
        Os.sysconf(OsConstants._SC_CLK_TCK)
    }.getOrDefault(100L).coerceAtLeast(1L)

    data class CachedAppMeta(
        val appName: String,
        val versionName: String?,
        val isSystemApp: Boolean,
        val uid: Int?,
        val sourceDir: String?,
        val dataDir: String?,
        val nativeLibDir: String?,
        val apkSizeBytes: Long?,
    )

    private data class UidNetworkTotals(
        val wifiRx: Long = 0L,
        val wifiTx: Long = 0L,
        val mobileRx: Long = 0L,
        val mobileTx: Long = 0L,
    ) {
        val total: Long get() = wifiRx + wifiTx + mobileRx + mobileTx
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getCachedAppIcon(packageName: String): ImageBitmap? {
        return iconCache.get(packageName)
    }

    suspend fun loadAppIcon(packageName: String): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(packageName)?.let { return@withContext it }
            val imageBitmap = runCatching {
                val drawable = packageManager.getApplicationIcon(packageName)
                drawable.toBitmap(width = 72, height = 72, config = Bitmap.Config.ARGB_8888)
                    .asImageBitmap()
            }.getOrNull()
            if (imageBitmap != null) {
                iconCache.put(packageName, imageBitmap)
            }
            imageBitmap
        }
    }

    fun trimCachesForBackground() {
        appMetaCache.evictAll()
        iconCache.evictAll()
        prevProcessTicks.clear()
        prevUidTotalBytes.clear()
        prevSystemCpuSample = null
        prevSelfCpuTimeMs = null
        prevTotalRxBytes = -1L
        prevTotalTxBytes = -1L
        prevSampleWallMs = 0L
    }

    suspend fun collectSnapshot(): SystemSnapshot = withContext(Dispatchers.IO) {
        snapshotMutex.withLock {
            val nowMs = System.currentTimeMillis()
            val wallElapsedMs = SystemClock.elapsedRealtime()
            val deltaWallMs = if (prevSampleWallMs > 0L) wallElapsedMs - prevSampleWallMs else 0L

            val hasUsageAccess = hasUsageStatsPermission()
            val memoryMetrics = collectMemoryMetrics()
            val cpuMetrics = collectCpuMetrics()
            val networkMetrics = collectNetworkMetrics(nowMs, deltaWallMs, hasUsageAccess)
            val deviceMetrics = collectDeviceMetrics(wallElapsedMs)
            val processes = collectProcesses(
                nowMs = nowMs,
                deltaWallMs = deltaWallMs,
                totalMemBytes = memoryMetrics.totalBytes,
                hasUsageAccess = hasUsageAccess,
            )

            prevSampleWallMs = wallElapsedMs

            SystemSnapshot(
                timestampMs = nowMs,
                hasUsageAccess = hasUsageAccess,
                cpu = cpuMetrics,
                memory = memoryMetrics,
                network = networkMetrics,
                device = deviceMetrics,
                processes = processes,
            )
        }
    }

    private fun collectMemoryMetrics(): SystemMemoryMetrics {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val procMem = runCatching {
            File("/proc/meminfo").takeIf { it.canRead() }?.readText()
                ?.let { ProcFileParser.parseProcMemInfo(it) }
        }.getOrNull()

        val totalBytes = memInfo.totalMem.coerceAtLeast(procMem?.memTotalBytes ?: 1L)
        val availableBytes = memInfo.availMem.coerceIn(0L, totalBytes)
        val usedBytes = (totalBytes - availableBytes).coerceAtLeast(0L)
        val usagePercent = ((usedBytes.toFloat() / totalBytes.toFloat()) * 100f).coerceIn(0f, 100f)

        appendHistory(ramHistory, usagePercent)

        return SystemMemoryMetrics(
            totalBytes = totalBytes,
            availableBytes = availableBytes,
            usedBytes = usedBytes,
            usagePercent = usagePercent,
            thresholdBytes = memInfo.threshold,
            isLowMemory = memInfo.lowMemory,
            cachedBytes = procMem?.cachedBytes ?: 0L,
            buffersBytes = procMem?.buffersBytes ?: 0L,
            freeBytes = procMem?.memFreeBytes ?: availableBytes,
            swapTotalBytes = procMem?.swapTotalBytes ?: 0L,
            swapFreeBytes = procMem?.swapFreeBytes ?: 0L,
            history = ramHistory.toList(),
        )
    }

    private fun collectCpuMetrics(): SystemCpuMetrics {
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cores = readCoreFrequencies(coreCount)

        val procStatSample = runCatching {
            File("/proc/stat").takeIf { it.canRead() }?.readText()
                ?.let { ProcFileParser.parseProcStatCpu(it) }
        }.getOrNull()

        val source: CpuSource
        val cpuPercent: Float
        if (procStatSample != null) {
            source = CpuSource.PROC_STAT
            cpuPercent = prevSystemCpuSample?.let { prev ->
                ProcFileParser.computeCpuPercent(prev, procStatSample)
            } ?: estimateFromFrequencies(cores)
            prevSystemCpuSample = procStatSample
        } else {
            source = CpuSource.FREQ_SCALING
            cpuPercent = estimateFromFrequencies(cores)
        }

        val loadAvg = runCatching {
            File("/proc/loadavg").takeIf { it.canRead() }?.readText()
                ?.let { ProcFileParser.parseLoadAverage1m(it) }
        }.getOrNull()

        appendHistory(cpuHistory, cpuPercent)

        return SystemCpuMetrics(
            usagePercent = cpuPercent,
            coreCount = coreCount,
            source = source,
            cores = cores,
            loadAverage1m = loadAvg,
            history = cpuHistory.toList(),
        )
    }

    private fun collectNetworkMetrics(
        nowMs: Long,
        deltaWallMs: Long,
        hasUsageAccess: Boolean,
    ): SystemNetworkMetrics {
        val totalRx = TrafficStats.getTotalRxBytes()
        val totalTx = TrafficStats.getTotalTxBytes()

        var rxSpeed = 0L
        var txSpeed = 0L
        if (deltaWallMs > 0L && totalRx >= 0L && totalTx >= 0L &&
            prevTotalRxBytes >= 0L && prevTotalTxBytes >= 0L
        ) {
            val deltaSec = (deltaWallMs / 1000.0).coerceAtLeast(0.1)
            rxSpeed = ((totalRx - prevTotalRxBytes).coerceAtLeast(0L) / deltaSec).toLong()
            txSpeed = ((totalTx - prevTotalTxBytes).coerceAtLeast(0L) / deltaSec).toLong()
        }
        if (totalRx >= 0L) prevTotalRxBytes = totalRx
        if (totalTx >= 0L) prevTotalTxBytes = totalTx

        val speedKbps = (rxSpeed + txSpeed) / 1024f
        appendHistory(netSpeedHistoryKbps, speedKbps)

        // Query NetworkStatsManager every ~4 seconds to avoid IPC overhead at 500ms-1s polling
        if (hasUsageAccess && networkStatsManager != null &&
            (nowMs - lastNetworkStatsQueryMs >= 4000L || cachedPerUidNetwork.isEmpty())
        ) {
            refreshNetworkStatsSummary(nowMs)
            lastNetworkStatsQueryMs = nowMs
        }

        val totalToday = cachedDeviceWifiRx + cachedDeviceWifiTx +
            cachedDeviceMobileRx + cachedDeviceMobileTx

        return SystemNetworkMetrics(
            rxSpeedBytesPerSec = rxSpeed,
            txSpeedBytesPerSec = txSpeed,
            wifiRxBytesToday = cachedDeviceWifiRx,
            wifiTxBytesToday = cachedDeviceWifiTx,
            mobileRxBytesToday = cachedDeviceMobileRx,
            mobileTxBytesToday = cachedDeviceMobileTx,
            totalBytesToday = totalToday,
            speedHistoryKbps = netSpeedHistoryKbps.toList(),
        )
    }

    @Suppress("DEPRECATION")
    private fun refreshNetworkStatsSummary(nowMs: Long) {
        val nsm = networkStatsManager ?: return
        val startOfDay = startOfDayMillis()

        // Device-wide totals
        runCatching {
            val wifiBucket = nsm.querySummaryForDevice(ConnectivityManager.TYPE_WIFI, null, startOfDay, nowMs)
            cachedDeviceWifiRx = wifiBucket.rxBytes.coerceAtLeast(0L)
            cachedDeviceWifiTx = wifiBucket.txBytes.coerceAtLeast(0L)
        }
        runCatching {
            val mobileBucket = nsm.querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, startOfDay, nowMs)
            cachedDeviceMobileRx = mobileBucket.rxBytes.coerceAtLeast(0L)
            cachedDeviceMobileTx = mobileBucket.txBytes.coerceAtLeast(0L)
        }

        // Per-UID summary
        val uidTotals = mutableMapOf<Int, UidNetworkTotals>()
        readNetworkSummaryInto(nsm, ConnectivityManager.TYPE_WIFI, startOfDay, nowMs) { uid, rx, tx ->
            val prev = uidTotals[uid] ?: UidNetworkTotals()
            uidTotals[uid] = prev.copy(
                wifiRx = prev.wifiRx + rx,
                wifiTx = prev.wifiTx + tx,
            )
        }
        readNetworkSummaryInto(nsm, ConnectivityManager.TYPE_MOBILE, startOfDay, nowMs) { uid, rx, tx ->
            val prev = uidTotals[uid] ?: UidNetworkTotals()
            uidTotals[uid] = prev.copy(
                mobileRx = prev.mobileRx + rx,
                mobileTx = prev.mobileTx + tx,
            )
        }
        cachedPerUidNetwork = uidTotals
    }

    private fun readNetworkSummaryInto(
        nsm: NetworkStatsManager,
        networkType: Int,
        startMs: Long,
        endMs: Long,
        onBucket: (uid: Int, rx: Long, tx: Long) -> Unit,
    ) {
        runCatching {
            val stats = nsm.querySummary(networkType, null, startMs, endMs)
            try {
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    val rx = bucket.rxBytes.coerceAtLeast(0L)
                    val tx = bucket.txBytes.coerceAtLeast(0L)
                    if (rx > 0L || tx > 0L) {
                        onBucket(bucket.uid, rx, tx)
                    }
                }
            } finally {
                stats.close()
            }
        }
    }

    private fun readCoreFrequencies(coreCount: Int): List<CoreFrequencyInfo> {
        return (0 until coreCount).map { idx ->
            val basePath = "/sys/devices/system/cpu/cpu$idx/cpufreq"
            val curKhz = readIntFile("$basePath/scaling_cur_freq")
            val maxKhz = readIntFile("$basePath/cpuinfo_max_freq")
                ?: readIntFile("$basePath/scaling_max_freq")
            val online = readIntFile("/sys/devices/system/cpu/cpu$idx/online")
            CoreFrequencyInfo(
                coreIndex = idx,
                currentMhz = (curKhz ?: 0) / 1000,
                maxMhz = (maxKhz ?: 0) / 1000,
                isOnline = online != 0,
            )
        }
    }

    private fun estimateFromFrequencies(cores: List<CoreFrequencyInfo>): Float {
        val activeCores = cores.filter { it.isOnline && it.maxMhz > 0 && it.currentMhz > 0 }
        if (activeCores.isEmpty()) return 0f
        val sumCurrent = activeCores.sumOf { it.currentMhz }
        val sumMax = activeCores.sumOf { it.maxMhz }
        return if (sumMax > 0) ((sumCurrent.toFloat() / sumMax.toFloat()) * 100f).coerceIn(0f, 100f) else 0f
    }

    private fun readIntFile(path: String): Int? = runCatching {
        val file = File(path)
        if (file.canRead()) file.readText().trim().toIntOrNull() else null
    }.getOrNull()

    private fun collectDeviceMetrics(uptimeMillis: Long): DeviceHealthMetrics {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val tempCelsius = if (tempTenths > 0) tempTenths / 10f else null
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 }
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val currentUa = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        }.getOrNull()?.takeIf { it != Int.MIN_VALUE && it != 0 }
        val currentMa = currentUa?.let { raw ->
            // Some kernels return milliamps directly if magnitude < 10_000, most return microamps
            if (abs(raw) > 10_000) raw / 1000 else raw
        }

        val chargeCounterUah = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        }.getOrNull()?.takeIf { it != Int.MIN_VALUE && it > 0 }
        val chargeCounterMah = chargeCounterUah?.let { it / 1000 }

        val powerWatts = if (currentMa != null && voltageMv != null) {
            (abs(currentMa).toFloat() * voltageMv.toFloat()) / 1_000_000f
        } else {
            null
        }

        val thermalCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            powerManager?.currentThermalStatus ?: -1
        } else {
            -1
        }

        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        val displayModel = if (model.startsWith(manufacturer, ignoreCase = true)) {
            model
        } else {
            "$manufacturer $model".trim()
        }

        return DeviceHealthMetrics(
            deviceModel = displayModel,
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "ARM64",
            uptimeMillis = uptimeMillis,
            batteryPercent = batteryPct,
            batteryTempCelsius = tempCelsius,
            isCharging = isCharging,
            thermalStatusCode = thermalCode,
            batteryCurrentMa = currentMa,
            batteryVoltageMv = voltageMv,
            batteryPowerWatts = powerWatts,
            batteryChargeCounterMah = chargeCounterMah,
        )
    }

    private fun collectProcesses(
        nowMs: Long,
        deltaWallMs: Long,
        totalMemBytes: Long,
        hasUsageAccess: Boolean,
    ): List<AppProcessInfo> {
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val totalMemKb = (totalMemBytes / 1024L).coerceAtLeast(1L)
        val myPid = Process.myPid()

        // 1. Live OS Processes via ActivityManager
        val runningProcs = runCatching { activityManager.runningAppProcesses }.getOrNull().orEmpty()
        val pids = runningProcs.map { it.pid }.toIntArray()
        val memInfos = if (pids.isNotEmpty()) {
            runCatching { activityManager.getProcessMemoryInfo(pids) }.getOrNull()
        } else {
            null
        }

        val nextProcessTicks = mutableMapOf<Int, Long>()
        val liveByPackage = mutableMapOf<String, LiveProcData>()

        runningProcs.forEachIndexed { index, proc ->
            val memInfo = memInfos?.getOrNull(index)
            val totalPssKb = memInfo?.totalPss?.takeIf { it > 0 }

            val cpuPercent: Float? = if (proc.pid == myPid) {
                val currSelfCpuMs = Process.getElapsedCpuTime()
                val pct = prevSelfCpuTimeMs?.let { prevMs ->
                    if (deltaWallMs > 0L) {
                        val deltaCpu = (currSelfCpuMs - prevMs).coerceAtLeast(0L)
                        ((deltaCpu.toFloat() / deltaWallMs.toFloat()) / coreCount * 100f).coerceIn(0f, 100f)
                    } else 0f
                } ?: 0f
                prevSelfCpuTimeMs = currSelfCpuMs
                pct
            } else {
                val ticks = runCatching {
                    File("/proc/${proc.pid}/stat").takeIf { it.canRead() }?.readText()
                        ?.let { ProcFileParser.parseProcPidStatTicks(it) }
                }.getOrNull()
                if (ticks != null) {
                    nextProcessTicks[proc.pid] = ticks
                    val prev = prevProcessTicks[proc.pid]
                    if (prev != null && deltaWallMs > 0L) {
                        ProcFileParser.computeProcessCpuPercent(
                            prevProcTicks = prev,
                            currProcTicks = ticks,
                            deltaWallMs = deltaWallMs,
                            clkTck = clkTck,
                            coreCount = coreCount,
                        )
                    } else 0f
                } else {
                    null
                }
            }

            val procState = mapImportanceToState(proc.importance)
            val pkgList = proc.pkgList?.takeIf { it.isNotEmpty() }
                ?: arrayOf(proc.processName.substringBefore(':'))

            pkgList.forEach { pkg ->
                val existing = liveByPackage[pkg]
                if (existing == null || (totalPssKb ?: 0) > (existing.totalPssKb ?: 0)) {
                    liveByPackage[pkg] = LiveProcData(
                        pid = proc.pid,
                        uid = proc.uid,
                        state = procState,
                        cpuPercent = cpuPercent,
                        totalPssKb = totalPssKb,
                        nativePssKb = memInfo?.nativePss,
                        dalvikPssKb = memInfo?.dalvikPss,
                        otherPssKb = memInfo?.otherPss,
                        privateDirtyKb = memInfo?.totalPrivateDirty,
                        isSelf = proc.pid == myPid || pkg == context.packageName,
                    )
                }
            }
        }
        prevProcessTicks = nextProcessTicks

        // 2. Real-time Background & Foreground Activity via UsageStatsManager (when permitted)
        val usageStatsMap = mutableMapOf<String, UsageStats>()
        val eventStateMap = mutableMapOf<String, EventActivityState>()

        val usm = usageStatsManager
        if (hasUsageAccess && usm != null) {
            val startOfDay = startOfDayMillis()

            val dailyStats = runCatching {
                usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, nowMs)
            }.getOrNull().orEmpty()

            dailyStats.forEach { stats ->
                val existing = usageStatsMap[stats.packageName]
                if (existing == null || stats.lastTimeUsed > existing.lastTimeUsed) {
                    usageStatsMap[stats.packageName] = stats
                }
            }

            val eventsWindowStart = nowMs - 6L * 3600_000L
            val usageEvents = runCatching {
                usm.queryEvents(eventsWindowStart, nowMs)
            }.getOrNull()

            if (usageEvents != null) {
                val event = UsageEvents.Event()
                while (usageEvents.hasNextEvent()) {
                    usageEvents.getNextEvent(event)
                    val pkg = event.packageName ?: continue
                    val current = eventStateMap.getOrPut(pkg) { EventActivityState() }
                    current.lastEventTimeMs = maxOf(current.lastEventTimeMs, event.timeStamp)
                    when (event.eventType) {
                        UsageEvents.Event.ACTIVITY_RESUMED -> current.isActivityForeground = true
                        UsageEvents.Event.ACTIVITY_PAUSED,
                        UsageEvents.Event.ACTIVITY_STOPPED -> current.isActivityForeground = false
                        UsageEvents.Event.FOREGROUND_SERVICE_START -> current.hasActiveFgService = true
                        UsageEvents.Event.FOREGROUND_SERVICE_STOP -> current.hasActiveFgService = false
                        UsageEvents.Event.USER_INTERACTION -> current.hasRecentInteraction = true
                    }
                }
            }
        }

        // 3. Merge launcher packages + live processes + active usage packages
        val candidatePackages = linkedSetOf<String>()
        candidatePackages.addAll(liveByPackage.keys)
        candidatePackages.addAll(eventStateMap.keys)
        usageStatsMap.keys.forEach { pkg ->
            val stats = usageStatsMap[pkg]
            if (stats != null && (stats.totalTimeInForeground > 0L || stats.lastTimeUsed > nowMs - 24L * 3600_000L)) {
                candidatePackages.add(pkg)
            }
        }
        getLauncherPackages().forEach { candidatePackages.add(it) }

        val nextUidTotals = mutableMapOf<Int, Long>()

        val result = candidatePackages.mapNotNull { pkg ->
            val meta = resolveAppMeta(pkg)
            val live = liveByPackage[pkg]
            val stats = usageStatsMap[pkg]
            val evt = eventStateMap[pkg]
            val uid = live?.uid ?: meta.uid

            val lastUsed = maxOf(stats?.lastTimeUsed ?: 0L, evt?.lastEventTimeMs ?: 0L)
            val isRecentBackground = lastUsed > nowMs - 15L * 60_000L

            val state = when {
                live != null -> live.state
                evt?.isActivityForeground == true -> ProcessState.FOREGROUND
                evt?.hasActiveFgService == true -> ProcessState.FOREGROUND_SERVICE
                isRecentBackground -> ProcessState.BACKGROUND
                lastUsed > 0L -> ProcessState.CACHED
                else -> ProcessState.STANDBY
            }

            val standbyBucket = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                hasUsageAccess &&
                usm != null &&
                pkg == context.packageName
            ) {
                mapStandbyBucket(usm.appStandbyBucket)
            } else {
                StandbyBucket.UNKNOWN
            }

            val fgTime = stats?.totalTimeInForeground ?: 0L
            val fgServiceTime = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && stats != null) {
                stats.totalTimeForegroundServiceUsed
            } else {
                0L
            }

            val memoryShare = live?.totalPssKb?.let { pssKb ->
                ((pssKb.toFloat() / totalMemKb.toFloat()) * 100f).coerceIn(0f, 100f)
            }

            // Network stats per UID (NetworkStatsManager + live TrafficStats fallback)
            val uidNet = uid?.let { cachedPerUidNetwork[it] } ?: UidNetworkTotals()
            val trafficUidTotal = uid?.let { u ->
                val rx = TrafficStats.getUidRxBytes(u)
                val tx = TrafficStats.getUidTxBytes(u)
                if (rx >= 0L && tx >= 0L) rx + tx else null
            }
            val totalNetBytes = maxOf(uidNet.total, trafficUidTotal ?: 0L)
            var uidSpeed = 0L
            if (uid != null && totalNetBytes > 0L) {
                nextUidTotals[uid] = totalNetBytes
                val prevBytes = prevUidTotalBytes[uid]
                if (prevBytes != null && deltaWallMs > 0L) {
                    val deltaSec = (deltaWallMs / 1000.0).coerceAtLeast(0.1)
                    uidSpeed = ((totalNetBytes - prevBytes).coerceAtLeast(0L) / deltaSec).toLong()
                }
            }

            val isIgnoringBatteryOpt = runCatching {
                powerManager?.isIgnoringBatteryOptimizations(pkg) ?: false
            }.getOrDefault(false)

            val (impactScore, impactLevel) = computeBatteryImpact(
                state = state,
                foregroundTimeMs = fgTime,
                fgServiceTimeMs = fgServiceTime,
                cpuPercent = live?.cpuPercent,
                totalNetworkBytes = totalNetBytes,
                isIgnoringBatteryOpt = isIgnoringBatteryOpt,
            )

            AppProcessInfo(
                packageName = pkg,
                appName = meta.appName,
                versionName = meta.versionName,
                isSystemApp = meta.isSystemApp,
                pid = live?.pid,
                uid = uid,
                state = state,
                cpuPercent = live?.cpuPercent,
                memoryPssKb = live?.totalPssKb,
                nativePssKb = live?.nativePssKb,
                dalvikPssKb = live?.dalvikPssKb,
                otherPssKb = live?.otherPssKb,
                privateDirtyKb = live?.privateDirtyKb,
                memorySharePercent = memoryShare,
                standbyBucket = standbyBucket,
                foregroundTimeMs = fgTime,
                fgServiceTimeMs = fgServiceTime,
                lastTimeUsedMs = lastUsed,
                isSelfProcess = live?.isSelf == true || pkg == context.packageName,
                sourceDir = meta.sourceDir,
                dataDir = meta.dataDir,
                nativeLibDir = meta.nativeLibDir,
                apkSizeBytes = meta.apkSizeBytes,
                wifiRxBytes = uidNet.wifiRx,
                wifiTxBytes = uidNet.wifiTx,
                mobileRxBytes = uidNet.mobileRx,
                mobileTxBytes = uidNet.mobileTx,
                totalNetworkBytes = totalNetBytes,
                networkSpeedBytesPerSec = uidSpeed,
                isIgnoringBatteryOptimizations = isIgnoringBatteryOpt,
                batteryImpactScore = impactScore,
                batteryImpactLevel = impactLevel,
            )
        }

        prevUidTotalBytes = nextUidTotals
        return result
    }

    private fun computeBatteryImpact(
        state: ProcessState,
        foregroundTimeMs: Long,
        fgServiceTimeMs: Long,
        cpuPercent: Float?,
        totalNetworkBytes: Long,
        isIgnoringBatteryOpt: Boolean,
    ): Pair<Int, BatteryImpactLevel> {
        var score = 0
        score += when (state) {
            ProcessState.FOREGROUND -> 28
            ProcessState.FOREGROUND_SERVICE -> 24
            ProcessState.BACKGROUND -> 12
            ProcessState.CACHED -> 4
            ProcessState.STANDBY -> 0
        }
        // Up to 30 pts for today's foreground + background service runtime (1h = 30 pts)
        val activeMinutes = ((foregroundTimeMs + fgServiceTimeMs * 1.25) / 60_000.0).toInt()
        score += activeMinutes.coerceIn(0, 30)
        // Up to 20 pts for network volume (100 MB = 20 pts)
        val networkMb = (totalNetworkBytes / (1024.0 * 1024.0)).toInt()
        score += (networkMb / 5).coerceIn(0, 20)
        // Up to 15 pts for live CPU
        score += (cpuPercent?.toInt() ?: 0).coerceIn(0, 15)
        if (isIgnoringBatteryOpt) score += 7

        val clamped = score.coerceIn(0, 100)
        val level = when {
            clamped >= 45 -> BatteryImpactLevel.HIGH
            clamped >= 18 -> BatteryImpactLevel.MEDIUM
            else -> BatteryImpactLevel.LOW
        }
        return clamped to level
    }

    private fun getLauncherPackages(): List<String> {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
        return resolveInfos.mapNotNull { it.activityInfo?.packageName }.distinct()
    }

    private fun resolveAppMeta(packageName: String): CachedAppMeta {
        appMetaCache.get(packageName)?.let { return it }

        val meta = runCatching {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            val label = packageManager.getApplicationLabel(appInfo).toString()
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val srcDir = appInfo.sourceDir
            val apkSize = srcDir?.let { path ->
                runCatching { File(path).takeIf { it.exists() }?.length() }.getOrNull()
            }
            CachedAppMeta(
                appName = label,
                versionName = pkgInfo.versionName,
                isSystemApp = isSystem,
                uid = appInfo.uid,
                sourceDir = srcDir,
                dataDir = appInfo.dataDir,
                nativeLibDir = appInfo.nativeLibraryDir,
                apkSizeBytes = apkSize,
            )
        }.getOrElse {
            CachedAppMeta(
                appName = packageName.substringAfterLast('.').replaceFirstChar { c -> c.uppercase() },
                versionName = null,
                isSystemApp = packageName.startsWith("com.android.") || packageName == "android",
                uid = null,
                sourceDir = null,
                dataDir = null,
                nativeLibDir = null,
                apkSizeBytes = null,
            )
        }

        appMetaCache.put(packageName, meta)
        return meta
    }

    fun killBackgroundProcess(packageName: String): Boolean {
        if (packageName == context.packageName) return false
        return runCatching {
            activityManager.killBackgroundProcesses(packageName)
            true
        }.getOrDefault(false)
    }

    fun openUsageAccessSettings() {
        val specificIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val generalIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedSpecific = runCatching {
            if (specificIntent.resolveActivity(packageManager) != null) {
                context.startActivity(specificIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)

        if (!launchedSpecific) {
            runCatching { context.startActivity(generalIntent) }.onFailure {
                openOwnAppDetailsSettings()
            }
        }
    }

    fun openOwnAppDetailsSettings() {
        openAppDetailsSettings(context.packageName)
    }

    fun openAppDetailsSettings(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun launchApp(packageName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun startOfDayMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun mapImportanceToState(importance: Int): ProcessState {
        return when {
            importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> ProcessState.FOREGROUND
            importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> ProcessState.FOREGROUND_SERVICE
            importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> ProcessState.BACKGROUND
            else -> ProcessState.CACHED
        }
    }

    private fun mapStandbyBucket(bucket: Int): StandbyBucket {
        return when (bucket) {
            UsageStatsManager.STANDBY_BUCKET_ACTIVE -> StandbyBucket.ACTIVE
            UsageStatsManager.STANDBY_BUCKET_WORKING_SET -> StandbyBucket.WORKING_SET
            UsageStatsManager.STANDBY_BUCKET_FREQUENT -> StandbyBucket.FREQUENT
            UsageStatsManager.STANDBY_BUCKET_RARE -> StandbyBucket.RARE
            UsageStatsManager.STANDBY_BUCKET_RESTRICTED -> StandbyBucket.RESTRICTED
            else -> StandbyBucket.UNKNOWN
        }
    }

    private fun appendHistory(queue: ArrayDeque<Float>, value: Float) {
        if (queue.size >= HISTORY_LIMIT) {
            queue.removeFirst()
        }
        queue.addLast(value)
    }

    private data class LiveProcData(
        val pid: Int,
        val uid: Int,
        val state: ProcessState,
        val cpuPercent: Float?,
        val totalPssKb: Int?,
        val nativePssKb: Int?,
        val dalvikPssKb: Int?,
        val otherPssKb: Int?,
        val privateDirtyKb: Int?,
        val isSelf: Boolean,
    )

    private data class EventActivityState(
        var isActivityForeground: Boolean = false,
        var hasActiveFgService: Boolean = false,
        var hasRecentInteraction: Boolean = false,
        var lastEventTimeMs: Long = 0L,
    )

    companion object {
        private const val HISTORY_LIMIT = 30
        private const val META_CACHE_CAPACITY = 512
        private const val ICON_CACHE_CAPACITY = 128
    }
}
