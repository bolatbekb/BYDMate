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
    val sizes: List<BrickSize> = BrickSize.COMMON,
    val defaultViews: Map<String, String> = emptyMap(),
    /**
     * A brick with its own finished design (the cluster; later a skinned player…), not a set of metrics laid out
     * by the brick's size: the catalog shows these on their own tab («Кастомные»).
     */
    val custom: Boolean = false,
    /**
     * The parts are the design (the cluster, owner 2026-12-08): the driver cannot switch or reorder them, and the
     * brick always draws all of [metrics] — a choice stored by an older build is ignored. Each custom brick sets
     * its own rules; this one only fixes the parts.
     */
    val fixedParts: Boolean = false,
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
    const val CLUSTER = "cluster"

    /** «Две энергии» (the «Слои» home as a brick, owner 2026-12-09): the whole page, for every car. */
    const val TWO_ENERGIES = "twoEnergies"

    /** «Graphite» (the Graphite home as a brick, owner 2026-12-09): six blocks chosen in the panel ([GraphiteTile]). */
    const val GRAPHITE = "graphite"

    /** The navigator's live map on a virtual display (trial, owner 2026-12-08): half the page, picture only. */
    const val NAV_MAP = "navMap"

    /** The hydraulic suspension (DiSus): level, movement, clearance — read only (owner 2026-12-19). */
    const val DISUS = "disus"

    /**
     * What the cluster draws (owner's mockup 2026-12-06, «Лента»): the three dials (engine, both motors) and
     * their temperatures, the ranges (ours and the car's), the charge and the tank, the air and the pack, the
     * pack's health and 12 V (owner 2026-12-07: no tyres, trip or music any more), and in the top line the energy
     * mode, EV or HEV (owner 2026-12-08). The weather and the off-road mode come from their own sources.
     */
    val CLUSTER_METRICS: List<String> = listOf(
        "phev.rpm", "drive.rpmFront", "drive.rpmRear",
        "phev.coolant", "drive.motorTempF", "drive.motorTempR", "drive.invTempF", "drive.invTempR",
        "range.real", "range.realEv", "range.realFuel", "range.car", "range.fuel", "range.total",
        "bat.soc", "phev.fuel", "bat.toFull", "phev.fuelToFull", "climate.outside", "climate.inside", "bat.temp", "bat.soh", "health.v12",
        "phev.mode",
    )

    /**
     * The PHEV tile's six range numbers, read in pairs forecast/car (owner 2026-12-20, variant 3):
     * total (our forecast / the car's), pack = EV, tank. Fixed parts, like the cluster.
     */
    val PHEV_RANGE_METRICS: List<String> =
        listOf("range.real", "range.total", "range.realEv", "range.car", "range.realFuel", "range.fuel")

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

    private fun plain(id: String, catalog: CatalogGroup, sizes: List<BrickSize> = BrickSize.COMMON) =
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
        group(TRIP, "trip", CatalogGroup.TRIPS, listOf("km", "consumption", "fuel", "cost", "kwh", "duration", "avgSpeed")),
        // PHEV tile: our range forecast next to the car's own, three pairs — total, pack (EV), tank (owner 2026-12-20).
        fixed(PHEV, PHEV_RANGE_METRICS, CatalogGroup.PHEV, emptyMap(), phevOnly = true).copy(fixedParts = true),
        plain(SINGLE, CatalogGroup.SINGLE),
        plain(PLAYER, CatalogGroup.MEDIA, BrickSize.COMMON - BrickSize.C1x1),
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
        group(PERIOD, "period", CatalogGroup.TRIPS, listOf("todayKm", "cost", "km", "fuel", "kwh100")),
        plain(NAVIGATOR, CatalogGroup.INFO),
        plain(PHOTOS, CatalogGroup.MEDIA, PHOTO_SIZES),
        plain(MESSAGES, CatalogGroup.CAR),
        plain(CLIMATE_KEYS, CatalogGroup.CAR, CLIMATE_KEYS_SIZES),
        // the whole page and nothing smaller: the dials go under one another and need the room; PHEV only,
        // the engine's dial is the centre of it
        BrickTypeSpec(
            CLUSTER, CLUSTER_METRICS, CLUSTER_METRICS, standard, CatalogGroup.PHEV, phevOnly = true,
            sizes = listOf(BrickSize.C12x6), custom = true, fixedParts = true,
        ),
        // the «Две энергии» home in a brick: its own finished design, nothing to switch; EV and PHEV
        BrickTypeSpec(TWO_ENERGIES, emptyList(), emptyList(), standard, CatalogGroup.ENERGY, sizes = listOf(BrickSize.C12x6), custom = true, fixedParts = true),
        // the Graphite home in a brick: its blocks are chosen and swapped in the panel; EV and PHEV
        BrickTypeSpec(GRAPHITE, emptyList(), emptyList(), standard, CatalogGroup.INFO, sizes = listOf(BrickSize.C12x6), custom = true),
        // the navigator itself in half the page; for every car
        BrickTypeSpec(NAV_MAP, emptyList(), emptyList(), standard, CatalogGroup.INFO, sizes = listOf(BrickSize.C6x6), custom = true),
        // the hydraulic suspension, read only (owner 2026-12-19): its own design (like the weather/clock tiles,
        // custom = false), so it sits in the «Машина» group of the catalog, two sizes
        BrickTypeSpec(DISUS, emptyList(), emptyList(), standard, CatalogGroup.CAR, sizes = listOf(BrickSize.C4x2, BrickSize.M)),
    )

    private val index = ALL.associateBy { it.id }

    fun byId(id: String): BrickTypeSpec? = index[id]
}
