package com.bydmate.bricks

import kotlin.math.abs

/**
 * Push-on-drag: a brick dropped on others moves them out of the way. No chains - only bricks that
 * overlap the target move, and a pushed brick keeps its size and page.
 */
object Push {
    /**
     * New rects of every brick that changes when [id] is dropped at [target], the dragged one included.
     * Empty when [target] is its own rect. Null when [id] is not on the [page], [target] is out of the grid
     * or of another size, or a covered brick has no place.
     *
     * One covered brick that fits at the dragged brick's old top-left swaps there. Otherwise the covered
     * bricks are placed one by one (larger area, then smaller row, then smaller col), each at the free
     * top-left nearest by |dcol|+|drow| to its own (ties: smaller row, then smaller col).
     */
    fun plan(page: BrickPage, id: String, target: CellRect): Map<String, CellRect>? {
        val dragged = page.bricks.firstOrNull { it.id == id } ?: return null
        val old = dragged.rect
        if (!Grid.inBounds(target) || target.w != old.w || target.h != old.h) return null
        if (target == old) return emptyMap()
        val others = page.bricks.filter { it.id != id }
        val (covered, unmoved) = others.partition { Grid.overlaps(it.rect, target) }
        val result = linkedMapOf(id to target)
        if (covered.size == 1) {
            val v = covered.first()
            val spot = CellRect(old.col, old.row, v.rect.w, v.rect.h)
            if (Grid.inBounds(spot) && !Grid.overlaps(spot, target) && unmoved.none { Grid.overlaps(it.rect, spot) }) {
                result[v.id] = spot
                return result
            }
        }
        val blockers = ArrayList<CellRect>(unmoved.size + covered.size + 1)
        blockers.add(target)
        unmoved.forEach { blockers.add(it.rect) }
        val order = covered.sortedWith(
            compareBy<BrickInstance>({ -it.rect.w * it.rect.h }, { it.rect.row }, { it.rect.col }),
        )
        for (v in order) {
            val spot = nearestFree(v.rect, blockers) ?: return null
            result[v.id] = spot
            blockers.add(spot)
        }
        return result
    }

    private fun nearestFree(from: CellRect, blockers: List<CellRect>): CellRect? {
        val free = ArrayList<CellRect>()
        for (row in 0..Grid.ROWS - from.h) {
            for (col in 0..Grid.COLS - from.w) {
                val r = CellRect(col, row, from.w, from.h)
                if (blockers.none { Grid.overlaps(it, r) }) free.add(r)
            }
        }
        return free.minWithOrNull(compareBy({ abs(it.col - from.col) + abs(it.row - from.row) }, { it.row }, { it.col }))
    }
}

/** [Push.plan] without the dragged brick's own entry: what the others do. Empty when there is no plan. */
fun Push.preview(page: BrickPage, id: String, target: CellRect): Map<String, CellRect> =
    plan(page, id, target)?.filterKeys { it != id } ?: emptyMap()
