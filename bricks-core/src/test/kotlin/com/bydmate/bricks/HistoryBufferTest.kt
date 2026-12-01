package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryBufferTest {
    private val min = 60_000L

    @Test fun windowCutsByTime() {
        val b = HistoryBuffer()
        b.add("k", 0, 1.0)
        b.add("k", 4 * min, 2.0)
        b.add("k", 6 * min, 3.0)
        assertEquals(
            listOf(HistoryPoint(4 * min, 2.0), HistoryPoint(6 * min, 3.0)),
            b.window("k", 6 * min, 5),
        )
    }

    @Test fun oldDropped() {
        val b = HistoryBuffer()
        b.add("k", 0, 1.0)
        b.add("k", 61 * min, 2.0)
        assertEquals(listOf(HistoryPoint(61 * min, 2.0)), b.window("k", 61 * min, 120))
    }

    @Test fun nullIsGap() {
        val b = HistoryBuffer()
        b.add("k", 1000, null)
        assertEquals(listOf(HistoryPoint(1000, null)), b.window("k", 1000, 5))
    }

    @Test fun retainDropsOtherKeys() {
        val b = HistoryBuffer()
        b.add("a", 0, 1.0)
        b.add("b", 0, 2.0)
        b.retain(setOf("a"))
        assertEquals(listOf(HistoryPoint(0, 1.0)), b.window("a", 0, 5))
        assertEquals(emptyList<HistoryPoint>(), b.window("b", 0, 5))
    }

    @Test fun clockBackClearsSeries() {
        val b = HistoryBuffer()
        b.add("k", 10_000, 1.0)
        b.add("k", 5_000, 2.0)
        assertEquals(listOf(HistoryPoint(5_000, 2.0)), b.window("k", 5_000, 60))
    }

    @Test fun windowIncludesExactStart() {
        val b = HistoryBuffer()
        b.add("k", 0, 1.0)
        b.add("k", 60_000, 2.0)
        assertEquals(listOf(HistoryPoint(60_000, 2.0)), b.window("k", 360_000, 5))
    }
}
