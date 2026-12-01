package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GridTest {
    private fun page(vararg r: Pair<String, CellRect>) =
        BrickPage("p", r.map { BrickInstance(it.first, "battery", "standard", it.second) })

    @Test fun boundsAreTwelveBySix() {
        assertTrue(Grid.inBounds(CellRect(0, 0, 12, 6)))
        assertFalse(Grid.inBounds(CellRect(9, 0, 4, 1)))
        assertFalse(Grid.inBounds(CellRect(0, 5, 1, 2)))
        assertFalse(Grid.inBounds(CellRect(-1, 0, 1, 1)))
        assertFalse(Grid.inBounds(CellRect(0, 0, 0, 1)))
    }

    @Test fun touchingEdgesDoNotOverlap() {
        assertFalse(Grid.overlaps(CellRect(0, 0, 4, 3), CellRect(4, 0, 4, 3)))
        assertTrue(Grid.overlaps(CellRect(0, 0, 4, 3), CellRect(3, 2, 2, 2)))
    }

    @Test fun canPlaceIgnoresItself() {
        val p = page("a" to CellRect(0, 0, 4, 3))
        assertFalse(Grid.canPlace(p, CellRect(2, 1, 4, 3)))
        assertTrue(Grid.canPlace(p, CellRect(2, 1, 4, 3), ignoreId = "a"))
    }

    @Test fun firstFreeScansRowMajor() {
        val p = page("a" to CellRect(0, 0, 4, 3))
        assertEquals(CellRect(4, 0, 4, 3), Grid.firstFree(p, 4, 3))
        assertNull(Grid.firstFree(page("a" to CellRect(0, 0, 12, 6)), 1, 1))
    }

    @Test fun hugeValuesDoNotOverflow() {
        assertFalse(Grid.inBounds(CellRect(Int.MAX_VALUE, 0, 2, 1)))
        assertFalse(Grid.inBounds(CellRect(0, Int.MAX_VALUE, 1, 2)))
        assertFalse(Grid.inBounds(CellRect(1, 1, Int.MAX_VALUE, 1)))
        assertFalse(Grid.overlaps(CellRect(0, 0, 2, 2), CellRect(Int.MAX_VALUE, 0, 2, 2)))
        assertTrue(Grid.overlaps(CellRect(0, 0, 2, 2), CellRect(1, 1, Int.MAX_VALUE, Int.MAX_VALUE)))
    }
}
