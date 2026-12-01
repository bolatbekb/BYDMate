package com.bydmate.bricks

object Templates {
    @Suppress("LongParameterList") // a private template builder, positional cell + optional single settings
    private fun brick(
        typeId: String, used: MutableMap<String, Int>, col: Int, row: Int, size: BrickSize,
        metric: String?, view: String?,
    ): BrickInstance {
        val n = (used[typeId] ?: 0) + 1
        used[typeId] = n
        val id = if (n == 1) "t-$typeId" else "t-$typeId-$n"
        val settings = if (metric != null) {
            BrickSettings(metrics = listOf(metric), views = if (view != null) mapOf(metric to view) else emptyMap())
        } else {
            BrickSettings()
        }
        return BrickInstance(id, typeId, STANDARD_DESIGN, CellRect(col, row, size.w, size.h), settings)
    }

    fun default(isPhev: Boolean): BrickLayout {
        val used = mutableMapOf<String, Int>()
        fun b(t: String, c: Int, r: Int, s: BrickSize, metric: String? = null, view: String? = null) =
            brick(t, used, c, r, s, metric, view)
        val m = BrickSize.M
        val s = BrickSize.S
        val l = BrickSize.L
        val single = BrickTypes.SINGLE
        val pages = if (isPhev) {
            listOf(
                BrickPage("page-1", listOf(
                    b(BrickTypes.BATTERY, 0, 0, m), b(BrickTypes.PHEV, 4, 0, m), b(BrickTypes.CLIMATE, 8, 0, m),
                    b(BrickTypes.PLAYER, 0, 3, m), b(BrickTypes.TRIP, 4, 3, m), b(BrickTypes.BUTTONS, 8, 3, m),
                )),
                BrickPage("page-2", listOf(
                    b(BrickTypes.BATTERY, 0, 0, l), b(single, 0, 4, s, "phev.fuel", VIEW_RING),
                    b(single, 3, 4, s, "climate.outside", VIEW_NUMBER), b(BrickTypes.PHEV, 6, 0, l),
                    b(BrickTypes.TRIP, 6, 4, s), b(single, 9, 4, s, "drive.speed", VIEW_NUMBER),
                )),
            )
        } else {
            listOf(
                BrickPage("page-1", listOf(
                    b(BrickTypes.BATTERY, 0, 0, m), b(BrickTypes.CLIMATE, 4, 0, m), b(BrickTypes.TRIP, 8, 0, m),
                    b(BrickTypes.PLAYER, 0, 3, m), b(single, 4, 3, m, "bat.power", VIEW_GRAPH15),
                    b(BrickTypes.BUTTONS, 8, 3, m),
                )),
                BrickPage("page-2", listOf(
                    b(BrickTypes.CLIMATE, 0, 0, l), b(single, 0, 4, s, "drive.speed", VIEW_NUMBER),
                    b(single, 3, 4, s, "bat.soc", VIEW_RING), b(BrickTypes.BATTERY, 6, 0, l),
                    b(BrickTypes.TRIP, 6, 4, s), b(single, 9, 4, s, "climate.outside", VIEW_NUMBER),
                )),
            )
        }
        return BrickLayout(LAYOUT_VERSION, pages)
    }
}
