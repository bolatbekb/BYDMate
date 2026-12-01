package com.bydmate.bricks

const val EMPTY_HINT_SHARE = 0.25

object Gaps {
    /** Ruling 9: row-major scan, widest run first, then extend down. */
    fun emptyAreas(page: BrickPage): List<CellRect> {
        val used = usedCells(page)
        val out = ArrayList<CellRect>()
        for (row in 0 until Grid.ROWS) for (col in 0 until Grid.COLS) {
            if (used[row][col]) continue
            val area = areaAt(used, col, row)
            markUsed(used, area)
            out += area
        }
        return out
    }

    private fun markUsed(used: Array<BooleanArray>, area: CellRect) {
        for (r in area.row until area.row + area.h) for (c in area.col until area.col + area.w) used[r][c] = true
    }

    private fun usedCells(page: BrickPage): Array<BooleanArray> {
        val used = Array(Grid.ROWS) { BooleanArray(Grid.COLS) }
        for (b in page.bricks) for (r in b.rect.row until minOf(Grid.ROWS, b.rect.row + b.rect.h))
            for (c in b.rect.col until minOf(Grid.COLS, b.rect.col + b.rect.w)) if (r >= 0 && c >= 0) used[r][c] = true
        return used
    }

    /** The widest free run starting at ([col], [row]), extended down while whole rows below are free. */
    private fun areaAt(used: Array<BooleanArray>, col: Int, row: Int): CellRect {
        var w = 0
        while (col + w < Grid.COLS && !used[row][col + w]) w++
        var h = 1
        while (row + h < Grid.ROWS && (col until col + w).none { used[row + h][it] }) h++
        return CellRect(col, row, w, h)
    }

    /** Sizes that fit [area], largest area first; equal areas keep enum order (M before 3x4). */
    fun fittingSizes(area: CellRect): List<BrickSize> =
        BrickSize.entries.filter { it.w <= area.w && it.h <= area.h }.sortedByDescending { it.w * it.h }

    fun emptyShare(page: BrickPage): Double =
        emptyAreas(page).sumOf { it.w * it.h }.toDouble() / (Grid.COLS * Grid.ROWS)

    fun fillHintPage(layout: BrickLayout): Int? =
        layout.pages.indexOfFirst { emptyShare(it) > EMPTY_HINT_SHARE }.takeIf { it >= 0 }
}
