package com.bydmate.bricks

object EditOps {
    private fun BrickLayout.pageOrNull(page: Int): BrickPage? = pages.getOrNull(page)

    private fun BrickLayout.mapBrick(page: Int, id: String, f: (BrickInstance) -> BrickInstance): BrickLayout =
        copy(pages = pages.mapIndexed { i, p ->
            if (i == page) p.copy(bricks = p.bricks.map { if (it.id == id) f(it) else it }) else p
        })

    fun move(layout: BrickLayout, page: Int, id: String, col: Int, row: Int): BrickLayout? {
        val p = layout.pageOrNull(page) ?: return null
        val b = p.bricks.firstOrNull { it.id == id } ?: return null
        val r = b.rect.copy(col = col, row = row)
        if (!Grid.inBounds(r) || !Grid.canPlace(p, r, id)) return null
        return layout.mapBrick(page, id) { it.copy(rect = r) }
    }

    fun availableSizes(layout: BrickLayout, page: Int, id: String): Set<BrickSize> {
        val b = layout.pageOrNull(page)?.bricks?.firstOrNull { it.id == id } ?: return emptySet()
        val cur = sizeOf(b.rect)
        return BrickSize.entries.filter { it == cur || resize(layout, page, id, it) != null }.toSet()
    }

    /** Ruling 10. */
    fun resize(layout: BrickLayout, page: Int, id: String, size: BrickSize): BrickLayout? {
        val p = layout.pageOrNull(page) ?: return null
        val old = p.bricks.firstOrNull { it.id == id }?.rect ?: return null
        if (old.w == size.w && old.h == size.h) return layout
        val target: CellRect = if (size.w <= old.w && size.h <= old.h) {
            old.withSize(size)
        } else {
            var best: CellRect? = null
            var bestKey = Int.MAX_VALUE to Int.MAX_VALUE
            for (r in 0 until Grid.ROWS) for (c in 0 until Grid.COLS) {
                val cand = CellRect(c, r, size.w, size.h)
                val covers = c <= old.col && r <= old.row &&
                    c + size.w >= old.col + old.w && r + size.h >= old.row + old.h
                if (!covers || !Grid.inBounds(cand) || !Grid.canPlace(p, cand, id)) continue
                val dr = kotlin.math.abs(r - old.row)
                val key = (kotlin.math.abs(c - old.col) + dr) to dr
                if (key.first < bestKey.first || (key.first == bestKey.first && key.second < bestKey.second)) {
                    best = cand; bestKey = key
                }
            }
            best ?: return null
        }
        return layout.mapBrick(page, id) { it.copy(rect = target) }
    }

    fun remove(layout: BrickLayout, page: Int, id: String): BrickLayout =
        layout.copy(pages = layout.pages.mapIndexed { i, p ->
            if (i == page) p.copy(bricks = p.bricks.filterNot { it.id == id }) else p
        })

    fun add(
        layout: BrickLayout, page: Int, typeId: String, size: BrickSize,
        settings: BrickSettings = BrickSettings(), area: CellRect? = null,
    ): Pair<BrickLayout, String>? {
        val p = layout.pageOrNull(page) ?: return null
        val rect = if (area != null) {
            val r = CellRect(area.col, area.row, size.w, size.h)
            if (size.w > area.w || size.h > area.h || !Grid.inBounds(r) || !Grid.canPlace(p, r)) return null
            r
        } else {
            Grid.firstFree(p, size.w, size.h) ?: return null
        }
        val taken = layout.pages.flatMap { pg -> pg.bricks.map { it.id } }.toSet()
        val id = newBrickId(taken, typeId)
        val brick = BrickInstance(id, typeId, STANDARD_DESIGN, rect, settings)
        val next = layout.copy(pages = layout.pages.mapIndexed { i, pg ->
            if (i == page) pg.copy(bricks = pg.bricks + brick) else pg
        })
        return next to id
    }

    /** Ruling 11. */
    fun arrange(layout: BrickLayout, page: Int): BrickLayout {
        val p = layout.pageOrNull(page) ?: return layout
        var placed = BrickPage(p.id, emptyList())
        for (b in p.bricks.sortedWith(compareBy({ it.rect.row }, { it.rect.col }))) {
            val r = Grid.firstFree(placed, b.rect.w, b.rect.h) ?: return layout
            placed = placed.copy(bricks = placed.bricks + b.copy(rect = r))
        }
        val byId = placed.bricks.associateBy { it.id }
        val ordered = p.bricks.map { byId.getValue(it.id) }
        return layout.copy(pages = layout.pages.mapIndexed { i, pg -> if (i == page) p.copy(bricks = ordered) else pg })
    }

    fun updateSettings(layout: BrickLayout, page: Int, id: String, settings: BrickSettings): BrickLayout =
        layout.mapBrick(page, id) { it.copy(settings = settings) }
}
