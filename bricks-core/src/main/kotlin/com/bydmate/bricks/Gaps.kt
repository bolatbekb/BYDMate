package com.bydmate.bricks

const val EMPTY_HINT_SHARE = 0.25

object Gaps {
    /** Ruling 9: row-major scan, widest run first, then extend down. */
    fun emptyAreas(page: BrickPage): List<CellRect> {
        val used = Array(Grid.ROWS) { BooleanArray(Grid.COLS) }
        for (b in page.bricks) for (r in b.rect.row until minOf(Grid.ROWS, b.rect.row + b.rect.h))
            for (c in b.rect.col until minOf(Grid.COLS, b.rect.col + b.rect.w)) if (r >= 0 && c >= 0) used[r][c] = true
        val out = ArrayList<CellRect>()
        for (row in 0 until Grid.ROWS) for (col in 0 until Grid.COLS) {
            if (used[row][col]) continue
            var w = 0
            while (col + w < Grid.COLS && !used[row][col + w]) w++
            var h = 1
            while (row + h < Grid.ROWS && (col until col + w).none { used[row + h][it] }) h++
            for (r in row until row + h) for (c in col until col + w) used[r][c] = true
            out += CellRect(col, row, w, h)
        }
        return out
    }

    fun fittingSizes(area: CellRect): List<BrickSize> =
        BrickSize.entries.filter { it.w <= area.w && it.h <= area.h }.sortedByDescending { it.w * it.h }

    fun emptyShare(page: BrickPage): Double =
        emptyAreas(page).sumOf { it.w * it.h }.toDouble() / (Grid.COLS * Grid.ROWS)

    fun fillHintPage(layout: BrickLayout): Int? =
        layout.pages.indexOfFirst { emptyShare(it) > EMPTY_HINT_SHARE }.takeIf { it >= 0 }
}
