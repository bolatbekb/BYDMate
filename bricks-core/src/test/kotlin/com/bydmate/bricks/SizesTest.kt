package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SizesTest {
    @Test fun threeSizes() = assertEquals(listOf(3 to 2, 4 to 3, 6 to 4), BrickSize.entries.map { it.w to it.h })

    @Test fun sizeOfExactOnly() {
        assertEquals(BrickSize.M, sizeOf(CellRect(8, 3, 4, 3)))
        assertNull(sizeOf(CellRect(0, 0, 6, 3)))
    }

    @Test fun snapOrderByDistanceThenSmaller() {
        assertEquals(listOf(BrickSize.L, BrickSize.M, BrickSize.S), snapOrder(6, 3))
        assertEquals(listOf(BrickSize.S, BrickSize.M, BrickSize.L), snapOrder(3, 3)) // S and M tie at 1 -> smaller first
        assertEquals(listOf(BrickSize.M, BrickSize.S, BrickSize.L), snapOrder(4, 3))
        assertEquals(listOf(BrickSize.L, BrickSize.M, BrickSize.S), snapOrder(12, 6))
        assertEquals(listOf(BrickSize.S, BrickSize.M, BrickSize.L), snapOrder(2, 1))
    }

    @Test fun withSizeKeepsCorner() = assertEquals(CellRect(6, 2, 3, 2), CellRect(6, 2, 6, 4).withSize(BrickSize.S))
}
