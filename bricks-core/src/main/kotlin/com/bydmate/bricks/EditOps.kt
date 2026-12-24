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

    /**
     * [move] that pushes the bricks on the target out of the way ([Push.plan]). Null when there is no plan;
     * the same layout when nothing changes. The order of the page's bricks is kept.
     */
    fun movePushing(layout: BrickLayout, page: Int, id: String, col: Int, row: Int): BrickLayout? {
        val p = layout.pageOrNull(page) ?: return null
        val b = p.bricks.firstOrNull { it.id == id } ?: return null
        val plan = Push.plan(p, id, b.rect.copy(col = col, row = row)) ?: return null
        if (plan.isEmpty()) return layout
        return layout.copy(pages = layout.pages.mapIndexed { i, pg ->
            if (i == page) pg.copy(bricks = pg.bricks.map { br -> plan[br.id]?.let { br.copy(rect = it) } ?: br }) else pg
        })
    }

    /**
     * The brick at [size] with its [anchor] corner where it was (the handle at the opposite corner was
     * dragged). Null if the new rect is out of the grid or on another brick; the same size is no change.
     */
    fun resizeAnchored(layout: BrickLayout, page: Int, id: String, size: BrickSize, anchor: Corner): BrickLayout? {
        val p = layout.pageOrNull(page) ?: return null
        val old = p.bricks.firstOrNull { it.id == id }?.rect ?: return null
        if (old.w == size.w && old.h == size.h) return layout
        val r = old.anchoredTo(size, anchor)
        if (!Grid.inBounds(r) || !Grid.canPlace(p, r, id)) return null
        return layout.mapBrick(page, id) { it.copy(rect = r) }
    }

    /**
     * What a corner drag that wants [wantW] x [wantH] cells (from the [anchor]) shows: of the sizes in
     * [snapOrder] of the want, the first that fits at the anchor (the brick's own size always does).
     * [AnchoredSnap.blocked] says the nearest size to the want does not fit there.
     */
    @Suppress("LongParameterList") // an edit entry point: layout + page + brick + anchor + the wanted w x h
    fun snapAnchored(layout: BrickLayout, page: Int, id: String, anchor: Corner, wantW: Int, wantH: Int): AnchoredSnap {
        val old = layout.pageOrNull(page)?.bricks?.firstOrNull { it.id == id }?.rect
        val brick = layout.pageOrNull(page)?.bricks?.firstOrNull { it.id == id }
        val allowed = brick?.let { allowedSizes(it.typeId, it.settings) } ?: BrickSize.entries
        val order = snapOrder(maxOf(1, wantW), maxOf(1, wantH), allowed)
        val cur = old?.let { sizeOf(it)?.takeIf { s -> s in allowed } ?: order.first() }
            ?: return AnchoredSnap(order.first(), true)
        val fit = order.firstOrNull { it == cur || resizeAnchored(layout, page, id, it, anchor) != null } ?: cur
        return AnchoredSnap(fit, fit != order.first())
    }

    fun remove(layout: BrickLayout, page: Int, id: String): BrickLayout =
        layout.copy(pages = layout.pages.mapIndexed { i, p ->
            if (i == page) p.copy(bricks = p.bricks.filterNot { it.id == id }) else p
        })

    @Suppress("LongParameterList") // an edit entry point: layout + page + type + size, optional settings and area
    fun add(
        layout: BrickLayout, page: Int, typeId: String, size: BrickSize,
        settings: BrickSettings = BrickSettings(), area: CellRect? = null,
    ): Pair<BrickLayout, String>? {
        if (size !in allowedSizes(typeId, settings)) return null
        val p = layout.pageOrNull(page) ?: return null
        val rect = if (area != null) {
            val r = CellRect(area.col, area.row, size.w, size.h)
            if (!fitsArea(p, area, r)) return null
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

    fun updateDesign(layout: BrickLayout, page: Int, id: String, designId: String): BrickLayout =
        layout.mapBrick(page, id) { it.copy(designId = designId) }
}

/** The rect of [s] that keeps the [anchor] corner of this one. */
private fun CellRect.anchoredTo(s: BrickSize, anchor: Corner): CellRect = CellRect(
    col = if (anchor.left) col else col + w - s.w,
    row = if (anchor.top) row else row + h - s.h,
    w = s.w,
    h = s.h,
)

private fun fitsArea(p: BrickPage, area: CellRect, r: CellRect) =
    r.w <= area.w && r.h <= area.h && Grid.inBounds(r) && Grid.canPlace(p, r)
