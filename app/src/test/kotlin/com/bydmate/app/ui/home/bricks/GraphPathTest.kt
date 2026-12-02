package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.HistoryPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class GraphPathTest {
    private val now = 10_000_000L
    private val w = 300f
    private val h = 100f

    private fun pt(secAgo: Int, v: Double?) = HistoryPoint(now - secAgo * 1000L, v)

    @Test fun gapSplitsSegments() {
        val pts = listOf(pt(40, 1.0), pt(30, null), pt(20, 2.0), pt(10, 3.0))
        val segs = graphSegments(pts, now, 5, w, h)
        assertEquals(listOf(1, 2), segs.map { it.size })
        assertEquals(h, segs[0][0].y, 0.001f) // 1 is the window's min
        assertEquals(0f, segs[1][1].y, 0.001f) // 3 is its max
    }

    @Test fun flatLineIsCentred() {
        val segs = graphSegments(listOf(pt(30, 5.0), pt(20, 5.0), pt(10, 5.0)), now, 5, w, h)
        assertEquals(1, segs.size)
        segs[0].forEach { assertEquals(h / 2f, it.y, 0.001f) }
    }

    @Test fun xMapsWindowToWidth() {
        val segs = graphSegments(listOf(pt(5 * 60, 1.0), pt(0, 2.0)), now, 5, w, h)
        assertEquals(0f, segs[0][0].x, 0.001f)
        assertEquals(w, segs[0][1].x, 0.001f)
    }

    @Test fun minMaxScaled() {
        val segs = graphSegments(listOf(pt(20, 10.0), pt(10, 20.0)), now, 5, w, h)
        assertEquals(h, segs[0][0].y, 0.001f)
        assertEquals(0f, segs[0][1].y, 0.001f)
    }

    @Test fun nothingButGapsIsEmpty() {
        assertEquals(emptyList<List<GPoint>>(), graphSegments(listOf(pt(10, null)), now, 5, w, h))
    }

    @Test fun splitsNumberFromUnit() {
        assertEquals("12.5" to " кВт", splitValue("12.5 кВт"))
        assertEquals("-3" to "°", splitValue("-3°"))
        assertEquals("80" to "%", splitValue("80%"))
        assertEquals("≈38" to " л", splitValue("≈38 л"))
        assertEquals("—" to "", splitValue("—"))
        assertEquals("EV" to "", splitValue("EV"))
    }

    @Test fun windowRangeIsMinAndMaxOfValues() {
        val pts = listOf(HistoryPoint(0, 3.0), HistoryPoint(1, null), HistoryPoint(2, -1.0))
        assertEquals(-1.0 to 3.0, windowRange(pts))
    }

    @Test fun windowRangeOfNothingIsNull() {
        assertEquals(null, windowRange(listOf(HistoryPoint(0, null))))
    }
}
