package com.bydmate.app.fork.fidprobe

import org.junit.Assert.assertEquals
import org.junit.Test

class LivenessMonitorTest {

    // Small thresholds for the test: a 1 s loaded run of at least 3 ticks.
    private fun monitor() = LivenessMonitor(windowMs = 1_000L, minLoadedTicks = 3)

    @Test
    fun `a rising temperature under load is alive, never stuck`() {
        val m = monitor()
        assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(10, underLoad = true, nowMs = 0))
        assertEquals(LivenessMonitor.Verdict.ALIVE, m.offer(11, underLoad = true, nowMs = 500))
        assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(12, underLoad = true, nowMs = 1_000))
        assertEquals(LivenessMonitor.Verdict.ALIVE, m.offer(13, underLoad = true, nowMs = 2_000))
    }

    @Test
    fun `a frozen value under load for the whole window is stuck`() {
        val m = monitor()
        assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(44, underLoad = true, nowMs = 0))
        assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(44, underLoad = true, nowMs = 500))
        assertEquals(LivenessMonitor.Verdict.STUCK, m.offer(44, underLoad = true, nowMs = 1_000))
    }

    @Test
    fun `a frozen value without load is never stuck`() {
        val m = monitor()
        repeat(10) { i -> assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(44, underLoad = false, nowMs = i * 1_000L)) }
    }

    @Test
    fun `load interrupted before the window resets the run`() {
        val m = monitor()
        m.offer(44, underLoad = true, nowMs = 0)
        m.offer(44, underLoad = true, nowMs = 500)
        assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(44, underLoad = false, nowMs = 700)) // reset
        // run restarts; not long enough yet
        assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(44, underLoad = true, nowMs = 900))
        assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(44, underLoad = true, nowMs = 1_100))
        assertEquals(LivenessMonitor.Verdict.STUCK, m.offer(44, underLoad = true, nowMs = 1_950))
    }

    @Test
    fun `too few ticks within the window is not stuck`() {
        val m = LivenessMonitor(windowMs = 1_000L, minLoadedTicks = 10)
        m.offer(44, underLoad = true, nowMs = 0)
        assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(44, underLoad = true, nowMs = 1_000)) // only 2 ticks
    }

    @Test
    fun `a null value resets the run`() {
        val m = monitor()
        m.offer(44, underLoad = true, nowMs = 0)
        assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(null, underLoad = true, nowMs = 500))
        assertEquals(LivenessMonitor.Verdict.WATCHING, m.offer(44, underLoad = true, nowMs = 1_000))
    }
}
