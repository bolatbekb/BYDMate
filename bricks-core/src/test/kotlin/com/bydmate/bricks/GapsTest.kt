package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GapsTest {
    private val lOnly = BrickPage("p", listOf(BrickInstance("a", "battery", STANDARD_DESIGN, CellRect(0, 0, 6, 4))))
    @Test fun areasGreedy() = assertEquals(listOf(CellRect(6, 0, 6, 6), CellRect(0, 4, 6, 2)), Gaps.emptyAreas(lOnly))
    @Test fun emptyPageIsOneArea() = assertEquals(listOf(CellRect(0, 0, 12, 6)), Gaps.emptyAreas(BrickPage("p", emptyList())))
    @Test fun fullPageHasNoAreas() = assertEquals(emptyList<CellRect>(), Gaps.emptyAreas(Templates.default(false).pages[0]))
    @Test fun fitting() {
        assertEquals(listOf(BrickSize.C6x6, BrickSize.C5x6, BrickSize.L, BrickSize.C4x6, BrickSize.C4x4, BrickSize.M, BrickSize.C3x4, BrickSize.C3x3, BrickSize.C4x2, BrickSize.C6x1, BrickSize.S, BrickSize.C5x1, BrickSize.C3x1, BrickSize.C2x1, BrickSize.C1x2, BrickSize.C1x1), Gaps.fittingSizes(CellRect(6, 0, 6, 6)))
        assertEquals(listOf(BrickSize.C4x2, BrickSize.C6x1, BrickSize.S, BrickSize.C5x1, BrickSize.C3x1, BrickSize.C2x1, BrickSize.C1x2, BrickSize.C1x1), Gaps.fittingSizes(CellRect(0, 4, 6, 2)))
        assertEquals(listOf(BrickSize.C2x1, BrickSize.C1x2, BrickSize.C1x1), Gaps.fittingSizes(CellRect(0, 0, 2, 2)))
    }
    @Test fun share() { assertEquals(48.0 / 72, Gaps.emptyShare(lOnly), 1e-9); assertEquals(0.0, Gaps.emptyShare(Templates.default(true).pages[1]), 1e-9) }
    @Test fun hintPage() {
        fun ms(n: Int) = BrickPage("p$n", (0 until n).map { i -> BrickInstance("m$i", "trip", STANDARD_DESIGN, CellRect((i % 3) * 4, (i / 3) * 3, 4, 3)) })
        assertEquals(1, Gaps.fillHintPage(BrickLayout(pages = listOf(Templates.default(false).pages[0], lOnly))))
        assertEquals(0, Gaps.fillHintPage(BrickLayout(pages = listOf(ms(4)))))
        assertNull(Gaps.fillHintPage(BrickLayout(pages = listOf(ms(5)))))
    }
}
