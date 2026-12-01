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
}
