package com.bydmate.bricks

import com.bydmate.bricks.BrickSize.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SizesTest {
    @Test fun nineSizesInOrder() = assertEquals(
        listOf(1 to 1, 2 to 1, 3 to 1, 3 to 2, 3 to 3, 4 to 3, 3 to 4, 4 to 4, 6 to 4), BrickSize.entries.map { it.w to it.h })
    @Test fun labels() = assertEquals(
        listOf("1\u00D71", "2\u00D71", "3\u00D71", "3\u00D72", "3\u00D73", "4\u00D73", "3\u00D74", "4\u00D74", "6\u00D74"),
        BrickSize.entries.map { it.label })
    @Test fun sizeOfExactOnly() {
        assertEquals(C3x4, sizeOf(CellRect(0, 0, 3, 4))); assertEquals(M, sizeOf(CellRect(8, 3, 4, 3)))
        assertNull(sizeOf(CellRect(0, 0, 6, 3))); assertNull(sizeOf(CellRect(0, 0, 2, 2)))
    }
    @Test fun snapOrderAll() = assertEquals(listOf(L, M, C3x3, C4x4, S, C3x4, C3x1, C2x1, C1x1), snapOrder(6, 3))
    @Test fun snapOrderAllowed() = assertEquals(
        listOf(C2x1, S, C3x1, C3x3, M, C3x4, C4x4, L), snapOrder(2, 2, BrickSize.entries - C1x1))
    @Test fun snapOrderExactFirst() {
        assertEquals(C3x3, snapOrder(3, 3).first()); assertEquals(listOf(C1x1, C2x1), snapOrder(1, 1).take(2))
    }
    @Test fun shapes() = assertEquals(
        listOf(SizeShape.TINY, SizeShape.ROW, SizeShape.ROW, SizeShape.BOX, SizeShape.TALL, SizeShape.BOX, SizeShape.TALL, SizeShape.BOX, SizeShape.BOX),
        BrickSize.entries.map { it.shape })
    @Test fun graphRoomBySize() = assertEquals(
        listOf(false, false, true, false, true, true, true, true, true), BrickSize.entries.map(::graphRoom))
    @Test fun withSizeKeepsCorner() = assertEquals(CellRect(6, 2, 3, 2), CellRect(6, 2, 6, 4).withSize(S))
}
