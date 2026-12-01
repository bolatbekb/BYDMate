package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.CellRect
import com.bydmate.bricks.Corner
import org.junit.Assert.assertEquals
import org.junit.Test

class BrickGeometryTest {
    @Test fun cellsSplitTheArea() = assertEquals(CellSize(160f, 120f), cellSize(1920f, 720f))

    @Test fun boxHasHalfGapInset() =
        assertEquals(BrickBox(4f, 4f, 632f, 352f), brickBounds(CellRect(0, 0, 4, 3), CellSize(160f, 120f), 8f))

    @Test fun lastCellEndsAtTheEdge() {
        val b = brickBounds(CellRect(11, 5, 1, 1), CellSize(160f, 120f), 8f)
        assertEquals(1920f - 4f, b.x + b.w)
        assertEquals(720f - 4f, b.y + b.h)
    }

    @Test fun dropSnapsAndClamps() {
        assertEquals(CellRect(2, 0, 3, 2), dropCell(CellRect(0, 0, 3, 2), 250f, -50f, CellSize(160f, 120f)))
        assertEquals(CellRect(9, 4, 3, 2), dropCell(CellRect(0, 0, 3, 2), 5000f, 5000f, CellSize(160f, 120f)))
    }

    @Test fun handleWantFromTheOppositeCorner() {
        val c = CellSize(160f, 120f)
        val r = CellRect(4, 2, 3, 2)
        assertEquals(3 to 2, handleWant(r, Corner.BOTTOM_RIGHT, 0f, 0f, c))
        assertEquals(4 to 3, handleWant(r, Corner.BOTTOM_RIGHT, 170f, 100f, c))
        assertEquals(4 to 3, handleWant(r, Corner.TOP_LEFT, -170f, -100f, c))
        assertEquals(2 to 3, handleWant(r, Corner.TOP_RIGHT, -150f, -100f, c))
        assertEquals(1 to 1, handleWant(r, Corner.BOTTOM_LEFT, 5000f, -5000f, c))
    }
}
