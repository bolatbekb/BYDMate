package com.bydmate.app.fork.disus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisusReadingTest {
    // order: level, process, ultraHigh, ultraLow, clearance, height
    @Suppress("LongParameterList") // one optional per read fid, for readable per-case overrides
    private fun read(level: Int? = null, process: Int? = null, ultraHigh: Int? = null, ultraLow: Int? = null,
                     clearance: Int? = null, height: Int? = null) =
        decodeDisus(listOf(level, process, ultraHigh, ultraLow, clearance, height))

    @Test fun `ultra high wins over the level`() {
        assertEquals(DisusLevel.ULTRA_HIGH, read(level = 3, ultraHigh = 2).level)
    }

    @Test fun `exiting ultra low is not ultra`() {
        assertEquals(DisusLevel.LOW, read(level = 1, ultraLow = 1).level)
    }

    @Test fun `levels 1 2 3`() {
        assertEquals(DisusLevel.LOW, read(level = 1).level)
        assertEquals(DisusLevel.STANDARD, read(level = 2).level)
        assertEquals(DisusLevel.HIGH, read(level = 3).level)
    }

    @Test fun `process up and down`() {
        assertEquals(DisusMove.UP, read(process = 1).move)
        assertEquals(DisusMove.DOWN, read(process = 2).move)
        assertEquals(DisusMove.NONE, read(process = 3).move)
        assertEquals(DisusMove.NONE, read(process = null).move)
    }

    @Test fun `sentinels give null`() {
        val r = read(level = 65535, clearance = 65535, height = -10013)
        assertNull(r.level)
        assertNull(r.clearanceMm)
        assertNull(r.heightMm)
    }

    @Test fun `real values from the log are accepted`() {
        val r = read(level = 2, clearance = 228, height = 1939)
        assertEquals(DisusLevel.STANDARD, r.level)
        assertEquals(228, r.clearanceMm)
        assertEquals(1939, r.heightMm)
    }

    @Test fun `the read order is level process ultraHigh ultraLow clearance height`() {
        assertEquals(listOf(DisusFids.LEVEL, DisusFids.PROCESS, DisusFids.ULTRA_HIGH, DisusFids.ULTRA_LOW, DisusFids.CLEARANCE, DisusFids.HEIGHT), DisusFids.all)
    }
}
