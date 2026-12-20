package com.bydmate.app.fork.disus

import com.bydmate.app.data.vehicle.BatchReadItem
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DisusSourceTest {

    private fun ok(vararg values: Int?) = values.map { v -> (if (v == null) 1 else 0) to (v ?: 0) }

    @Test fun `polls every tick while collected`() = runTest {
        var reads = 0
        val flow = disusFlow({ reads++; ok(2, 3, null, null, 228, 1939) }, pollMs = 1_000L)
        val out = flow.take(3).toList()
        assertEquals(3, reads)
        assertEquals(DisusLevel.STANDARD, out.first()!!.level)
    }

    @Test fun `a failed batch emits null`() = runTest {
        val out = disusFlow({ null }, pollMs = 1_000L).take(1).toList()
        assertNull(out.single())
    }

    @Test fun `a non-zero read status drops that field`() = runTest {
        // level read fails (status 1); process and clearance read fine
        val reply = listOf(1 to 2, 0 to 2, 0 to 0, 0 to 0, 0 to 228, 0 to 1939)
        val r = disusFlow({ reply }, pollMs = 1_000L).take(1).toList().single()!!
        assertNull(r.level)
        assertEquals(DisusMove.DOWN, r.move) // process 2 = lowering, read fine
        assertEquals(228, r.clearanceMm)
    }

    @Test fun `the demo cycles through all five levels`() = runTest {
        val seen = (0 until 5).map { demoDisus(it * 20_000L).level }.toSet()
        assertEquals(DisusLevel.entries.toSet(), seen)
        assertTrue(demoDisus(18_000L).move != DisusMove.NONE) // moving in the last 5 s of a window
        assertEquals(DisusMove.NONE, demoDisus(1_000L).move)
    }

    @Test fun `the batch reads all six suspension fids`() = runTest {
        var items: List<BatchReadItem>? = null
        disusFlow({ items = it; null }, pollMs = 1_000L).take(1).toList()
        assertEquals(DisusFids.all.size, items!!.size)
        assertEquals(DisusFids.all.map { it.second }, items!!.map { it.fid })
    }
}
