package com.bydmate.bricks

data class CatalogEntry(val type: BrickTypeSpec, val size: BrickSize?)

object Catalog {
    fun types(isPhev: Boolean): List<BrickTypeSpec> =
        BrickTypes.ALL.filter { isPhev || !it.phevOnly }.sortedBy { it.group.ordinal }

    fun forArea(types: List<BrickTypeSpec>, area: CellRect): List<CatalogEntry> {
        val fit = Gaps.fittingSizes(area)
        val entries = types.map { t -> CatalogEntry(t, fit.firstOrNull { it in t.sizes }) }
        return entries.filter { it.size != null } + entries.filter { it.size == null }
    }

    /**
     * The sizes of [type] that have room, in the type's order: inside the gap [area], or, with no
     * area, wherever [Grid.firstFree] finds free cells on [page].
     */
    fun roomSizes(type: BrickTypeSpec, area: CellRect?, page: BrickPage): List<BrickSize> =
        type.sizes.filter { s ->
            if (area != null) s.w <= area.w && s.h <= area.h else Grid.firstFree(page, s.w, s.h) != null
        }
}
