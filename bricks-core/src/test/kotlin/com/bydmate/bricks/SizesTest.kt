package com.bydmate.bricks

import com.bydmate.bricks.BrickSize.C1x1
import com.bydmate.bricks.BrickSize.C2x1
import com.bydmate.bricks.BrickSize.C3x1
import com.bydmate.bricks.BrickSize.C5x1
import com.bydmate.bricks.BrickSize.C3x3
import com.bydmate.bricks.BrickSize.C3x4
import com.bydmate.bricks.BrickSize.C4x2
import com.bydmate.bricks.BrickSize.C4x4
import com.bydmate.bricks.BrickSize.L
import com.bydmate.bricks.BrickSize.M
import com.bydmate.bricks.BrickSize.S
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SizesTest {
    @Test fun labelIsWidthByHeight() = BrickSize.entries.forEach { assertEquals("${it.w}\u00D7${it.h}", it.label) }
    @Test fun sizesAreUnique() = assertEquals(BrickSize.entries.size, BrickSize.entries.map { it.w to it.h }.toSet().size)
    @Test fun sizeOfExactOnly() {
        assertEquals(C3x4, sizeOf(CellRect(0, 0, 3, 4))); assertEquals(M, sizeOf(CellRect(8, 3, 4, 3)))
        assertNull(sizeOf(CellRect(0, 0, 6, 3))); assertNull(sizeOf(CellRect(0, 0, 2, 2)))
    }
    @Test fun snapOrderAll() = assertEquals(listOf(L, M, C5x1, C4x2, C3x3, C4x4, S, C3x4, C3x1, C2x1, C1x1), snapOrder(6, 3))
    @Test fun snapOrderAllowed() = assertEquals(
        listOf(C2x1, S, C3x1, C4x2, C3x3, M, C3x4, C5x1, C4x4, L), snapOrder(2, 2, BrickSize.COMMON - C1x1))
    @Test fun snapOrderExactFirst() {
        assertEquals(C3x3, snapOrder(3, 3).first()); assertEquals(listOf(C1x1, C2x1), snapOrder(1, 1).take(2))
    }
    @Test fun snapOrderPutsC4x2BetweenSAndC3x3() {
        assertEquals(C4x2, snapOrder(4, 2).first())
        assertEquals(listOf(S, C4x2, C3x3), BrickSize.entries.filter { it in listOf(S, C4x2, C3x3) })
        assertEquals(C5x1, BrickSize.entries[3])
        assertEquals(S, BrickSize.entries[4]); assertEquals(C4x2, BrickSize.entries[5]); assertEquals(C3x3, BrickSize.entries[6])
    }
    @Test fun wholePageIsTheTwelfthAndNotCommon() {
        assertEquals(listOf(BrickSize.C12x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C6x6, BrickSize.C7x6, BrickSize.C8x6), BrickSize.entries.takeLast(6))
        assertEquals(12 to 6, BrickSize.C12x6.w to BrickSize.C12x6.h)
        assertEquals("12×6", BrickSize.C12x6.label)
        assertEquals(BrickSize.entries - BrickSize.C12x6 - BrickSize.APP_TILE.toSet() - BrickSize.C1x2, BrickSize.COMMON)
        assertEquals(SizeShape.BOX, BrickSize.C12x6.shape)
        assertEquals(BrickSize.C12x6, sizeOf(CellRect(0, 0, 12, 6)))
        // never offered by a snap unless the type allows it
        assertTrue(BrickSize.C12x6 !in snapOrder(12, 6))
        assertEquals(BrickSize.C12x6, snapOrder(12, 6, listOf(BrickSize.C12x6)).single())
        assertEquals(BrickSize.COMMON, allowedSizes("noSuchType"))
        // half the page: only the navigator's map takes it
        assertTrue(BrickSize.C6x6 !in snapOrder(6, 6))
        assertEquals(BrickSize.C6x6, snapOrder(6, 6, listOf(BrickSize.C6x6)).single())
    }
    @Test fun sizePlanC4x2() = assertEquals(SizePlan(3, 1, false), sizePlan(C4x2, true).also { assertEquals(it, sizePlan(C4x2, false)) })
    @Test fun withSizeKeepsCorner() = assertEquals(CellRect(6, 2, 3, 2), CellRect(6, 2, 6, 4).withSize(S))
}
