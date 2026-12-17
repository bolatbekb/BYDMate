package com.bydmate.app.fork.cells.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** BYD Han 83.2 kWh: 264 cells, the one-byte count says 255 (log 2026-12-17: 849 V / 3.21 V ≈ 264). */
class SaturatedCountTest {
    private fun han(): CellStreamSnapshot {
        val c = FakeClock(); val a = CellStreamAssembler(c)
        feedPack(a, cells = 264, probes = 18, declared = 255)
        return a.snapshot(true, 0, 0L)
    }

    /** The pack voltage of the synthetic pack: 264 cells of 3300 + i % 5 mV. */
    private val hanV = ((0 until 264).sumOf { 3300 + it % 5 } / 1000.0).toInt()

    @Test fun `a saturated count is read from the stream when the cells add up to the pack`() {
        val r = readingOf(han(), packV = hanV) as CellReading.Complete
        assertEquals(264, r.cellsMv.size)
        assertEquals(18, r.probesC.size)
    }

    @Test fun `without the pack voltage or with a wrong one the saturated pack stays unread`() {
        assertEquals(CellReading.Unsupported(255, 18), readingOf(han()))
        assertEquals(CellReading.Unsupported(255, 18), readingOf(han(), packV = 700))
    }

    @Test fun `a real 255-cell pack still reads by its count`() {
        val c = FakeClock(); val a = CellStreamAssembler(c)
        feedPack(a, cells = 255, probes = 18)
        val r = readingOf(a.snapshot(true, 0, 0L)) as CellReading.Complete
        assertEquals(255, r.cellsMv.size)
    }

    @Test fun `a declared count under 255 is not overridden by the stream`() {
        val c = FakeClock(); val a = CellStreamAssembler(c)
        feedPack(a, cells = 190, probes = 18, declared = 184)
        assertTrue(readingOf(a.snapshot(true, 0, 0L), packV = 627) is CellReading.Unsupported)
    }

    @Test fun `the sum check allows the read-time spread only`() {
        val mv = IntArray(264) { 3300 }
        assertTrue(addsUpToPack(mv, 871))
        assertTrue(!addsUpToPack(mv, 900))
        assertTrue(!addsUpToPack(mv, null))
    }
}
