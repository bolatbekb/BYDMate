package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.CellRect
import com.bydmate.bricks.Corner
import com.bydmate.bricks.Grid
import kotlin.math.roundToInt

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

/**
 * Where a brick at [r] lands after a drag by [dx], [dy] (the units of [c]): the drag rounded to whole
 * cells, the rect kept inside the grid. Its size does not change.
 */
fun dropCell(r: CellRect, dx: Float, dy: Float, c: CellSize): CellRect = r.copy(
    col = (r.col + (dx / c.w).roundToInt()).coerceIn(0, Grid.COLS - r.w),
    row = (r.row + (dy / c.h).roundToInt()).coerceIn(0, Grid.ROWS - r.h),
)

/**
 * The w x h a drag of the [handle] corner of [r] by [dx], [dy] (the units of [c]) asks for, measured
 * from the opposite corner: rounded to whole cells, at least 1 x 1.
 */
fun handleWant(r: CellRect, handle: Corner, dx: Float, dy: Float, c: CellSize): Pair<Int, Int> {
    val w = r.w + (if (handle.left) -dx else dx) / c.w
    val h = r.h + (if (handle.top) -dy else dy) / c.h
    return maxOf(1, w.roundToInt()) to maxOf(1, h.roundToInt())
}
