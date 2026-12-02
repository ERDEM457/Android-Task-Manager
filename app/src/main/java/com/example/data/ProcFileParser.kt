package com.example.data

data class CpuTickSample(
    val activeTicks: Long,
    val totalTicks: Long,
)

data class ProcMemInfo(
    val memTotalBytes: Long = 0L,
    val memFreeBytes: Long = 0L,
    val memAvailableBytes: Long = 0L,
    val buffersBytes: Long = 0L,
    val cachedBytes: Long = 0L,
    val swapTotalBytes: Long = 0L,
    val swapFreeBytes: Long = 0L,
)

object ProcFileParser {

    fun parseProcStatCpu(content: String): CpuTickSample? {
        val firstLine = content.lineSequence()
            .firstOrNull { it.startsWith("cpu ") }
            ?: return null

        val parts = firstLine.trim().split(WHITESPACE_REGEX)
        // Expected: cpu user nice system idle iowait irq softirq [steal ...]
        if (parts.size < 5) return null

        val values = parts.drop(1).mapNotNull { it.toLongOrNull() }
        if (values.size < 4) return null

        val user = values[0]
        val nice = values[1]
        val system = values[2]
        val idle = values[3]
        val iowait = values.getOrElse(4) { 0L }
        val irq = values.getOrElse(5) { 0L }
        val softirq = values.getOrElse(6) { 0L }
        val steal = values.getOrElse(7) { 0L }

        val totalIdle = idle + iowait
        val active = user + nice + system + irq + softirq + steal
        val total = active + totalIdle
        return CpuTickSample(activeTicks = active, totalTicks = total)
    }

    fun computeCpuPercent(prev: CpuTickSample, curr: CpuTickSample): Float {
        val deltaTotal = curr.totalTicks - prev.totalTicks
        val deltaActive = curr.activeTicks - prev.activeTicks
        if (deltaTotal <= 0L) return 0f
        return ((deltaActive.toFloat() / deltaTotal.toFloat()) * 100f).coerceIn(0f, 100f)
    }

    fun parseProcMemInfo(content: String): ProcMemInfo {
        var memTotal = 0L
        var memFree = 0L
        var memAvailable = 0L
        var buffers = 0L
        var cached = 0L
        var swapTotal = 0L
        var swapFree = 0L

        content.lineSequence().forEach { line ->
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) return@forEach
            val key = line.substring(0, colonIdx).trim()
            val valueKb = line.substring(colonIdx + 1)
                .trim()
                .split(WHITESPACE_REGEX)
                .firstOrNull()
                ?.toLongOrNull()
                ?: return@forEach
            val bytes = valueKb * 1024L
            when (key) {
                "MemTotal" -> memTotal = bytes
                "MemFree" -> memFree = bytes
                "MemAvailable" -> memAvailable = bytes
                "Buffers" -> buffers = bytes
                "Cached" -> cached = bytes
                "SwapTotal" -> swapTotal = bytes
                "SwapFree" -> swapFree = bytes
            }
        }

        return ProcMemInfo(
            memTotalBytes = memTotal,
            memFreeBytes = memFree,
            memAvailableBytes = memAvailable,
            buffersBytes = buffers,
            cachedBytes = cached,
            swapTotalBytes = swapTotal,
            swapFreeBytes = swapFree,
        )
    }

    fun parseProcPidStatTicks(content: String): Long? {
        val closeParen = content.lastIndexOf(')')
        if (closeParen < 0 || closeParen + 2 >= content.length) return null
        val rest = content.substring(closeParen + 1).trim().split(WHITESPACE_REGEX)
        // After ')': index 0 is state (field 3), so utime (field 14) is index 11, stime (field 15) is index 12.
        if (rest.size <= 12) return null
        val utime = rest[11].toLongOrNull() ?: return null
        val stime = rest[12].toLongOrNull() ?: return null
        return utime + stime
    }

    fun computeProcessCpuPercent(
        prevProcTicks: Long,
        currProcTicks: Long,
        deltaWallMs: Long,
        clkTck: Long,
        coreCount: Int,
    ): Float {
        if (deltaWallMs <= 0L || clkTck <= 0L) return 0f
        val deltaTicks = (currProcTicks - prevProcTicks).coerceAtLeast(0L)
        val cpuSeconds = deltaTicks.toFloat() / clkTck.toFloat()
        val wallSeconds = deltaWallMs.toFloat() / 1000f
        val normalizedCores = coreCount.coerceAtLeast(1)
        return ((cpuSeconds / wallSeconds) / normalizedCores * 100f).coerceIn(0f, 100f)
    }

    fun parseLoadAverage1m(content: String): Float? {
        return content.trim()
            .split(WHITESPACE_REGEX)
            .firstOrNull()
            ?.toFloatOrNull()
    }

    private val WHITESPACE_REGEX = Regex("\\s+")
}
