package com.bydmate.bricks

/** [supported] null = all metrics of the type. */
data class DesignSpec(val id: String, val supported: Set<String>? = null)

data class BrickTypeSpec(
    val id: String,
    val minW: Int,
    val minH: Int,
    val maxW: Int,
    val maxH: Int,
    val metrics: List<String>,
    val defaults: List<String>,
    val designs: List<DesignSpec>,
    val phevOnly: Boolean = false,
)

object BrickTypes {
    const val BATTERY = "battery"
    const val CLIMATE = "climate"
    const val TRIP = "trip"
    const val PHEV = "phev"
    const val SINGLE = "single"
    const val PLAYER = "player"
    const val BUTTONS = "buttons"

    private val standard = listOf(DesignSpec(STANDARD_DESIGN))

    private fun keys(prefix: String) = Metrics.ALL.map { it.key }.filter { it.startsWith("$prefix.") }

    private fun group(id: String, prefix: String, defaults: List<String>, phevOnly: Boolean = false) =
        BrickTypeSpec(id, 3, 2, 12, 6, keys(prefix), defaults.map { "$prefix.$it" }, standard, phevOnly)

    val ALL: List<BrickTypeSpec> = listOf(
        group(BATTERY, "bat", listOf("soc", "power", "temp", "remain")),
        group(CLIMATE, "climate", listOf("inside", "outside", "set", "ac", "auto")),
        group(TRIP, "trip", listOf("km", "kwh", "consumption")),
        group(PHEV, "phev", listOf("fuel", "mode", "rpm", "fuelRange"), phevOnly = true),
        BrickTypeSpec(SINGLE, 2, 1, 6, 6, emptyList(), emptyList(), standard),
        BrickTypeSpec(PLAYER, 4, 2, 12, 6, emptyList(), emptyList(), standard),
        BrickTypeSpec(BUTTONS, 2, 1, 12, 6, emptyList(), emptyList(), standard),
    )

    private val index = ALL.associateBy { it.id }

    fun byId(id: String): BrickTypeSpec? = index[id]
}
