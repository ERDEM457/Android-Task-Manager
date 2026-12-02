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

enum class SortOption {
    CPU,
    MEMORY,
    ACTIVITY,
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

data class DeviceHealthMetrics(
    val deviceModel: String,
    val androidVersion: String,
    val abi: String,
    val uptimeMillis: Long,
    val batteryPercent: Int,
    val batteryTempCelsius: Float?,
    val isCharging: Boolean,
    val thermalStatusCode: Int,
)

data class PackageFileEntry(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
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
)

data class SystemSnapshot(
    val timestampMs: Long,
    val hasUsageAccess: Boolean,
    val cpu: SystemCpuMetrics,
    val memory: SystemMemoryMetrics,
    val device: DeviceHealthMetrics,
    val processes: List<AppProcessInfo>,
)
