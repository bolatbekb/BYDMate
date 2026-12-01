package com.bydmate.bricks

/** [supported] null = all metrics of the type. */
data class DesignSpec(val id: String, val supported: Set<String>? = null)

enum class CatalogGroup { ENERGY, PHEV, CLIMATE, TRIPS, INFO, MEDIA, BUTTONS, SINGLE }

data class BrickTypeSpec(
    val id: String,
    val metrics: List<String>,
    val defaults: List<String>,
    val designs: List<DesignSpec>,
    val group: CatalogGroup,
    val phevOnly: Boolean = false,
    val sizes: List<BrickSize> = BrickSize.entries,
    val defaultViews: Map<String, String> = emptyMap(),
)

object BrickTypes {
    const val BATTERY = "battery"
    const val CLIMATE = "climate"
    const val TRIP = "trip"
    const val PHEV = "phev"
    const val SINGLE = "single"
    const val PLAYER = "player"
    const val BUTTONS = "buttons"
    const val CLOCK = "clock"
    const val WEATHER = "weather"

    private val standard = listOf(DesignSpec(STANDARD_DESIGN))

    private fun keys(prefix: String) = Metrics.ALL.map { it.key }.filter { it.startsWith("$prefix.") }

    @Suppress("LongParameterList") // a private catalog builder, defaults for views and phevOnly
    private fun group(
        id: String,
        prefix: String,
        catalog: CatalogGroup,
        defaults: List<String>,
        views: Map<String, String> = emptyMap(),
        phevOnly: Boolean = false,
    ) = BrickTypeSpec(
        id, keys(prefix), defaults.map { "$prefix.$it" }, standard, catalog, phevOnly,
        defaultViews = views.mapKeys { "$prefix.${it.key}" },
    )

    private fun plain(id: String, catalog: CatalogGroup, sizes: List<BrickSize> = BrickSize.entries) =
        BrickTypeSpec(id, emptyList(), emptyList(), standard, catalog, sizes = sizes)

    val ALL: List<BrickTypeSpec> = listOf(
        group(
            BATTERY, "bat", CatalogGroup.ENERGY,
            listOf("soc", "power", "temp", "remain", "soh", "cellDelta", "voltage", "current"),
            mapOf("soc" to "ring", "power" to "graph15", "temp" to "bar"),
        ),
        group(
            CLIMATE, "climate", CatalogGroup.CLIMATE,
            listOf("inside", "outside", "ac", "set", "auto", "fan", "recirc", "compressor"),
            mapOf("compressor" to "graph15"),
        ),
        group(TRIP, "trip", CatalogGroup.TRIPS, listOf("km", "consumption", "kwh", "duration", "avgSpeed")),
        group(
            PHEV, "phev", CatalogGroup.PHEV,
            listOf("fuel", "mode", "rpm", "fuelRange", "evShare", "fuelTotal", "kmEv", "kmHev"),
            mapOf("fuel" to "bar", "rpm" to "graph5", "evShare" to "ring"),
            phevOnly = true,
        ),
        plain(SINGLE, CatalogGroup.SINGLE),
        plain(PLAYER, CatalogGroup.MEDIA, BrickSize.entries - BrickSize.C1x1),
        plain(BUTTONS, CatalogGroup.BUTTONS),
        plain(CLOCK, CatalogGroup.INFO),
        plain(WEATHER, CatalogGroup.INFO),
    )

    private val index = ALL.associateBy { it.id }

    fun byId(id: String): BrickTypeSpec? = index[id]
}
