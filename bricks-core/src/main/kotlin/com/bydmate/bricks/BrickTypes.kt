package com.bydmate.bricks

/** [supported] null = all metrics of the type. */
data class DesignSpec(val id: String, val supported: Set<String>? = null)

enum class CatalogGroup { ENERGY, PHEV, CLIMATE, CAR, TRIPS, INFO, MEDIA, BUTTONS, SINGLE }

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
    const val RANGE = "range"
    const val CHARGING = "charging"
    const val DRIVE = "drive"
    const val SPEEDO = "speedo"
    const val ENGINE = "engine"
    const val MOTORS = "motors"
    const val TYRES = "tyres"
    const val BODY = "body"
    const val CABIN = "cabin"
    const val HEALTH = "health"
    const val PERIOD = "period"
    const val NAVIGATOR = "navigator"
    const val PHOTOS = "photos"
    const val MESSAGES = "messages"
    const val CLIMATE_KEYS = "climateKeys"

    /** The slider needs room: from 3x2 (owner). */
    val PHOTO_SIZES: List<BrickSize> = listOf(
        BrickSize.S, BrickSize.C4x2, BrickSize.C3x3, BrickSize.M, BrickSize.C3x4, BrickSize.C4x4, BrickSize.L,
    )

    /** Five keys in a row need at least three cells across (no 1x1 / 2x1); 5x1 gives one cell per key. */
    val CLIMATE_KEYS_SIZES: List<BrickSize> = listOf(
        BrickSize.C3x1, BrickSize.C5x1, BrickSize.S, BrickSize.C4x2, BrickSize.C3x3, BrickSize.M, BrickSize.C4x4, BrickSize.L,
    )

    private val standard = listOf(DesignSpec(STANDARD_DESIGN))

    /** The dial faces a tachometer brick offers; the first is the classic ticked one ([STANDARD_DESIGN]). */
    private val dials = listOf(
        DesignSpec(STANDARD_DESIGN),
        DesignSpec(DIAL_MINIMAL),
        DesignSpec(DIAL_ARC),
        DesignSpec(DIAL_GAUGE),
        DesignSpec(DIAL_NEON),
    )

    private fun keys(prefix: String) = Metrics.ALL.map { it.key }.filter { it.startsWith("$prefix.") }

    @Suppress("LongParameterList") // a private catalog builder, defaults for views and phevOnly
    private fun group(
        id: String,
        prefix: String,
        catalog: CatalogGroup,
        defaults: List<String>,
        views: Map<String, String> = emptyMap(),
        phevOnly: Boolean = false,
        designs: List<DesignSpec> = standard,
    ) = BrickTypeSpec(
        id, keys(prefix), defaults.map { "$prefix.$it" }, designs, catalog, phevOnly,
        defaultViews = views.mapKeys { "$prefix.${it.key}" },
    )

    /** A group brick over explicit full metric keys (they may span several prefixes); all enabled by default. */
    private fun fixed(
        id: String,
        metrics: List<String>,
        catalog: CatalogGroup,
        views: Map<String, String>,
        phevOnly: Boolean = false,
        designs: List<DesignSpec> = standard,
    ) = BrickTypeSpec(id, metrics, metrics, designs, catalog, phevOnly, defaultViews = views)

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
        group(TRIP, "trip", CatalogGroup.TRIPS, listOf("km", "consumption", "cost", "kwh", "duration", "avgSpeed")),
        group(
            PHEV, "phev", CatalogGroup.PHEV,
            listOf("fuel", "fuelLitres", "fuelToFull", "mode", "rpm", "fuelRange", "evShare", "fuelTotal", "kmEv", "kmHev"),
            mapOf("fuel" to "bar", "rpm" to "graph5", "evShare" to "ring"),
            phevOnly = true,
        ),
        plain(SINGLE, CatalogGroup.SINGLE),
        plain(PLAYER, CatalogGroup.MEDIA, BrickSize.entries - BrickSize.C1x1),
        plain(BUTTONS, CatalogGroup.BUTTONS),
        plain(CLOCK, CatalogGroup.INFO),
        plain(WEATHER, CatalogGroup.INFO),
        group(RANGE, "range", CatalogGroup.ENERGY, listOf("real", "car", "consumption", "fuel", "total")),
        group(
            CHARGING, "charge", CatalogGroup.ENERGY, listOf("power", "soc", "gained", "duration", "cost"),
            mapOf("power" to "graph15", "soc" to "ring"),
        ),
        group(
            DRIVE, "drive", CatalogGroup.CAR,
            listOf("speed", "gear", "mode", "power", "split", "motorTempF", "motorTempR", "accel", "brake"),
            mapOf("speed" to "graph15", "split" to "bar", "accel" to "bar", "brake" to "bar"),
        ),
        fixed(
            SPEEDO, listOf("drive.speed", "drive.gear", "drive.mode"), CatalogGroup.CAR,
            mapOf("drive.speed" to VIEW_TACHO), designs = dials,
        ),
        fixed(
            ENGINE, listOf("phev.rpm", "phev.coolant", "phev.fuelTrip", "phev.fuelWeek"), CatalogGroup.PHEV,
            mapOf("phev.rpm" to VIEW_TACHO), phevOnly = true, designs = dials,
        ),
        fixed(
            MOTORS,
            listOf("drive.rpmFront", "drive.rpmRear", "drive.motorTempF", "drive.motorTempR", "drive.invTempF", "drive.invTempR"),
            CatalogGroup.CAR, mapOf("drive.rpmFront" to VIEW_TACHO), designs = dials,
        ),
        group(
            TYRES, "tyre", CatalogGroup.CAR, listOf("pressure", "temp"),
            designs = listOf(
                DesignSpec(STANDARD_DESIGN), DesignSpec(TYRES_GRID),
                DesignSpec(TYRES_STATUS), DesignSpec(TYRES_SEGMENTS),
            ),
        ),
        group(BODY, "body", CatalogGroup.CAR, listOf("lock", "doors", "trunk", "frunk", "windows", "sunroof", "hood")),
        group(CABIN, "cabin", CatalogGroup.CAR, listOf("belts", "seats", "lowBeam", "highBeam", "drl", "wipers")),
        group(HEALTH, "health", CatalogGroup.CAR, listOf("v12", "errors", "keyBattery", "alerts")),
        group(PERIOD, "period", CatalogGroup.TRIPS, listOf("todayKm", "cost", "km", "kwh100")),
        plain(NAVIGATOR, CatalogGroup.INFO),
        plain(PHOTOS, CatalogGroup.MEDIA, PHOTO_SIZES),
        plain(MESSAGES, CatalogGroup.CAR),
        plain(CLIMATE_KEYS, CatalogGroup.CAR, CLIMATE_KEYS_SIZES),
    )

    private val index = ALL.associateBy { it.id }

    fun byId(id: String): BrickTypeSpec? = index[id]
}
