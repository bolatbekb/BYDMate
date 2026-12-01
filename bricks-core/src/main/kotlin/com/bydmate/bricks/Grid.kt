package com.bydmate.bricks

object Grid {
    const val COLS = 12
    const val ROWS = 6
    const val MAX_PAGES = 5

    fun inBounds(r: CellRect): Boolean =
        r.col >= 0 && r.row >= 0 && r.w >= 1 && r.h >= 1 &&
            r.col.toLong() + r.w <= COLS && r.row.toLong() + r.h <= ROWS

    fun overlaps(a: CellRect, b: CellRect): Boolean =
        a.col < b.col.toLong() + b.w && b.col < a.col.toLong() + a.w &&
            a.row < b.row.toLong() + b.h && b.row < a.row.toLong() + a.h

    fun canPlace(page: BrickPage, r: CellRect, ignoreId: String? = null): Boolean =
        page.bricks.none { it.id != ignoreId && overlaps(it.rect, r) }

    fun firstFree(page: BrickPage, w: Int, h: Int): CellRect? {
        for (row in 0 until ROWS) {
            for (col in 0 until COLS) {
                val r = CellRect(col, row, w, h)
                if (inBounds(r) && canPlace(page, r)) return r
            }
        }
        return null
    }
}
