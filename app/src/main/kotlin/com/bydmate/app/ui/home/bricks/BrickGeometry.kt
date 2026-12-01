package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.CellRect
import com.bydmate.bricks.Grid

/** One grid cell of the «Конструктор» home, in the caller's units (px or dp). */
data class CellSize(val w: Float, val h: Float)

/** Where a brick is drawn: top-left corner and size, in the units of its [CellSize]. */
data class BrickBox(val x: Float, val y: Float, val w: Float, val h: Float)

/** The area split into [Grid.COLS] x [Grid.ROWS] equal cells. */
fun cellSize(areaW: Float, areaH: Float): CellSize = CellSize(areaW / Grid.COLS, areaH / Grid.ROWS)

/** The box of [r]: its cells, inset by half the [gap] on every side, so neighbours sit a whole gap apart. */
fun brickBounds(r: CellRect, c: CellSize, gap: Float): BrickBox {
    val half = gap / 2f
    return BrickBox(
        x = r.col * c.w + half,
        y = r.row * c.h + half,
        w = r.w * c.w - gap,
        h = r.h * c.h - gap,
    )
}
