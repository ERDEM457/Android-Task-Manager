package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProcFileParserTest {

    @Test
    fun `parseProcStatCpu computes delta CPU percentage accurately`() {
        val sample1 = ProcFileParser.parseProcStatCpu(
            "cpu  1000 100 500 8000 200 10 20 0 0 0\ncpu0 500 50 250 4000 100 5 10 0 0 0"
        )
        val sample2 = ProcFileParser.parseProcStatCpu(
            "cpu  1200 100 600 8700 200 10 20 0 0 0"
        )
        assertNotNull(sample1)
        assertNotNull(sample2)
        // deltaActive = 200 + 100 = 300; deltaIdle = 700; deltaTotal = 1000 => 30.0%
        val pct = ProcFileParser.computeCpuPercent(sample1!!, sample2!!)
        assertEquals(30.0f, pct, 0.05f)
    }

    @Test
    fun `parseProcMemInfo parses bytes from kilobytes`() {
        val memInfoText = """
            MemTotal:        8000000 kB
            MemFree:         1000000 kB
            MemAvailable:    3500000 kB
            Buffers:          150000 kB
            Cached:          2000000 kB
            SwapTotal:       2000000 kB
            SwapFree:        1800000 kB
        """.trimIndent()

        val parsed = ProcFileParser.parseProcMemInfo(memInfoText)
        assertEquals(8000000L * 1024L, parsed.memTotalBytes)
        assertEquals(3500000L * 1024L, parsed.memAvailableBytes)
        assertEquals(2000000L * 1024L, parsed.cachedBytes)
        assertEquals(1800000L * 1024L, parsed.swapFreeBytes)
    }

    @Test
    fun `parseProcPidStatTicks handles process names with spaces and parentheses`() {
        val statLine = "4210 (My App (Worker)) S 1 4210 4210 0 -1 4194304 100 0 0 0 150 50 0 0 20 0 12 0 1000"
        val ticks = ProcFileParser.parseProcPidStatTicks(statLine)
        assertEquals(200L, ticks)

        val cpuPct = ProcFileParser.computeProcessCpuPercent(
            prevProcTicks = 100L,
            currProcTicks = 200L,
            deltaWallMs = 1000L,
            clkTck = 100L,
            coreCount = 4,
        )
        // 100 ticks / 100 clkTck = 1.0 CPU sec over 1.0 wall sec across 4 cores = 25.0%
        assertEquals(25.0f, cpuPct, 0.05f)
    }

    @Test
    fun `parseProcStatCpu returns null for invalid input`() {
        assertNull(ProcFileParser.parseProcStatCpu("invalid content"))
    }
}
