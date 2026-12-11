package com.bydmate.bricks

object Pages {
    fun add(layout: BrickLayout): BrickLayout? {
        if (layout.pages.size >= Grid.MAX_PAGES) return null
        val id = newPageId(layout.pages.map { it.id }.toSet())
        return layout.copy(pages = layout.pages + BrickPage(id, emptyList()))
    }

    fun remove(layout: BrickLayout, index: Int): BrickLayout? {
        if (layout.pages.size <= 1 || index !in layout.pages.indices) return null
        return layout.copy(pages = layout.pages.filterIndexed { i, _ -> i != index })
    }

    fun move(layout: BrickLayout, from: Int, to: Int): BrickLayout {
        val n = layout.pages.size
        if (from !in 0 until n || to !in 0 until n || from == to) return layout
        val list = layout.pages.toMutableList()
        list.add(to, list.removeAt(from))
        return layout.copy(pages = list)
    }

    fun applyTemplate(layout: BrickLayout, page: Int, template: BrickLayout, whole: Boolean): BrickLayout {
        if (whole) return template
        val src = template.pages.firstOrNull() ?: return layout
        if (page !in layout.pages.indices) return layout
        val taken = layout.pages.filterIndexed { i, _ -> i != page }.flatMap { p -> p.bricks.map { it.id } }.toMutableSet()
        val fresh = src.bricks.map { b ->
            val id = newBrickId(taken, b.typeId)
            taken += id
            b.copy(id = id)
        }
        return layout.copy(pages = layout.pages.mapIndexed { i, p -> if (i == page) p.copy(bricks = fresh) else p })
    }

    /**
     * A retired home screen as its brick (owner 2026-12-10): [typeId] on a page of its own, the whole page, put first.
     * A layout that already has such a brick anywhere, or no room for another page, stays as it is.
     */
    fun withFrontTile(layout: BrickLayout, typeId: String, extra: Map<String, String> = emptyMap()): BrickLayout {
        if (layout.pages.size >= Grid.MAX_PAGES) return layout
        if (layout.pages.any { p -> p.bricks.any { it.typeId == typeId } }) return layout
        val pageId = newPageId(layout.pages.map { it.id }.toSet())
        val brickId = newBrickId(layout.pages.flatMap { p -> p.bricks.map { it.id } }.toSet(), typeId)
        val brick = BrickInstance(brickId, typeId, STANDARD_DESIGN, CellRect(0, 0, Grid.COLS, Grid.ROWS), BrickSettings(extra = extra))
        return layout.copy(pages = listOf(BrickPage(pageId, listOf(brick))) + layout.pages)
    }
}
