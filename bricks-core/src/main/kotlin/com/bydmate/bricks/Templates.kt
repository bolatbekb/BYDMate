package com.bydmate.bricks

object Templates {
    @Suppress("LongParameterList") // a private template builder, positional cell rect
    private fun brick(typeId: String, used: MutableMap<String, Int>, col: Int, row: Int, w: Int, h: Int): BrickInstance {
        val n = (used[typeId] ?: 0) + 1
        used[typeId] = n
        val id = if (n == 1) "t-$typeId" else "t-$typeId-$n"
        val settings = if (typeId == BrickTypes.SINGLE) {
            BrickSettings(metrics = listOf("bat.power"), views = mapOf("bat.power" to VIEW_GRAPH15))
        } else {
            BrickSettings()
        }
        return BrickInstance(id, typeId, STANDARD_DESIGN, CellRect(col, row, w, h), settings)
    }

    fun default(isPhev: Boolean): BrickLayout {
        val used = mutableMapOf<String, Int>()
        fun b(t: String, c: Int, r: Int, w: Int, h: Int) = brick(t, used, c, r, w, h)
        val pages = if (isPhev) {
            listOf(
                BrickPage("page-1", listOf(
                    b(BrickTypes.BATTERY, 0, 0, 4, 3), b(BrickTypes.PHEV, 4, 0, 4, 3),
                    b(BrickTypes.CLIMATE, 8, 0, 4, 3), b(BrickTypes.PLAYER, 0, 3, 6, 3),
                    b(BrickTypes.TRIP, 6, 3, 3, 3), b(BrickTypes.BUTTONS, 9, 3, 3, 3),
                )),
                BrickPage("page-2", listOf(b(BrickTypes.SINGLE, 0, 0, 4, 3))),
            )
        } else {
            listOf(
                BrickPage("page-1", listOf(
                    b(BrickTypes.BATTERY, 0, 0, 4, 3), b(BrickTypes.CLIMATE, 4, 0, 4, 3),
                    b(BrickTypes.TRIP, 8, 0, 4, 3), b(BrickTypes.PLAYER, 0, 3, 6, 3),
                    b(BrickTypes.SINGLE, 6, 3, 3, 3), b(BrickTypes.BUTTONS, 9, 3, 3, 3),
                )),
            )
        }
        return BrickLayout(LAYOUT_VERSION, pages)
    }
}
