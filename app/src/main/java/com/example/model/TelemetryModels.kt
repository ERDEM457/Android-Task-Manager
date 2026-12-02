package com.example.model

enum class ProcessState {
    FOREGROUND,
    FOREGROUND_SERVICE,
    BACKGROUND,
    CACHED,
    STANDBY,
}

enum class CpuSource {
    PROC_STAT,
    FREQ_SCALING,
}

enum class StandbyBucket {
    ACTIVE,
    WORKING_SET,
    FREQUENT,
    RARE,
    RESTRICTED,
    UNKNOWN,
}

enum class BatteryImpactLevel {
    LOW,
    MEDIUM,
    HIGH,
}

enum class SortOption {
    ACTIVITY,
    CPU,
    MEMORY,
    NETWORK,
    BATTERY,
    NAME,
}

enum class FilterOption {
    ALL,
    ACTIVE,
    BACKGROUND,
    SYSTEM,
}

enum class ThemePreference {
    SYSTEM,
    DARK,
    LIGHT,
}

data class CoreFrequencyInfo(
    val coreIndex: Int,
    val currentMhz: Int,
    val maxMhz: Int,
    val isOnline: Boolean,
)

data class SystemCpuMetrics(
    val usagePercent: Float,
    val coreCount: Int,
    val source: CpuSource,
    val cores: List<CoreFrequencyInfo>,
    val loadAverage1m: Float?,
    val history: List<Float>,
)

data class SystemMemoryMetrics(
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val usagePercent: Float,
    val thresholdBytes: Long,
    val isLowMemory: Boolean,
    val cachedBytes: Long,
    val buffersBytes: Long,
    val freeBytes: Long,
    val swapTotalBytes: Long,
    val swapFreeBytes: Long,
    val history: List<Float>,
)

data class SystemNetworkMetrics(
    val rxSpeedBytesPerSec: Long,
    val txSpeedBytesPerSec: Long,
    val wifiRxBytesToday: Long,
    val wifiTxBytesToday: Long,
    val mobileRxBytesToday: Long,
    val mobileTxBytesToday: Long,
    val totalBytesToday: Long,
    val speedHistoryKbps: List<Float>,
)

data class DeviceHealthMetrics(
    val deviceModel: String,
    val androidVersion: String,
    val abi: String,
    val uptimeMillis: Long,
    val batteryPercent: Int,
    val batteryTempCelsius: Float?,
    val isCharging: Boolean,
    val thermalStatusCode: Int,
    val batteryCurrentMa: Int? = null,
    val batteryVoltageMv: Int? = null,
    val batteryPowerWatts: Float? = null,
    val batteryChargeCounterMah: Int? = null,
)

data class PackageFileEntry(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val lastModifiedMs: Long = 0L,
    val canRead: Boolean = true,
    val canWrite: Boolean = false,
    val canExecute: Boolean = false,
)

data class FilePreviewResult(
    val fileName: String,
    val fullPath: String,
    val sizeBytes: Long,
    val isBinary: Boolean,
    val content: String,
)

data class AppProcessInfo(
    val packageName: String,
    val appName: String,
    val versionName: String?,
    val isSystemApp: Boolean,
    val pid: Int?,
    val uid: Int?,
    val state: ProcessState,
    val cpuPercent: Float?,
    val memoryPssKb: Int?,
    val nativePssKb: Int?,
    val dalvikPssKb: Int?,
    val otherPssKb: Int?,
    val privateDirtyKb: Int?,
    val memorySharePercent: Float?,
    val standbyBucket: StandbyBucket,
    val foregroundTimeMs: Long,
    val fgServiceTimeMs: Long,
    val lastTimeUsedMs: Long,
    val isSelfProcess: Boolean,
    val sourceDir: String? = null,
    val dataDir: String? = null,
    val nativeLibDir: String? = null,
    val apkSizeBytes: Long? = null,
    val wifiRxBytes: Long = 0L,
    val wifiTxBytes: Long = 0L,
    val mobileRxBytes: Long = 0L,
    val mobileTxBytes: Long = 0L,
    val totalNetworkBytes: Long = 0L,
    val networkSpeedBytesPerSec: Long = 0L,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val batteryImpactScore: Int = 0,
    val batteryImpactLevel: BatteryImpactLevel = BatteryImpactLevel.LOW,
)

data class SystemSnapshot(
    val timestampMs: Long,
    val hasUsageAccess: Boolean,
    val cpu: SystemCpuMetrics,
    val memory: SystemMemoryMetrics,
    val network: SystemNetworkMetrics,
    val device: DeviceHealthMetrics,
    val processes: List<AppProcessInfo>,
)
