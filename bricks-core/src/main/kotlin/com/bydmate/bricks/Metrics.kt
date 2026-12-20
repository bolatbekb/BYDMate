package com.bydmate.bricks

enum class MetricGroup { BATTERY, RANGE, PHEV, CLIMATE, DRIVE, TYRES, BODY, CABIN, TRIP, PERIOD, HEALTH, CHARGING }

/** SPAN = min/avg/max; MULTI = fixed positions (wheels, doors, windows, seats). */
enum class MetricKind { NUMBER, STATE, SPAN, MULTI }

/** EV = shown only when the car is not a PHEV. */
enum class Availability { ALL, PHEV, EV, CELL_DIAG }

/** The user-enabled function a metric's data depends on; null = polled on every tick. */
enum class Collect { CELLS, DTC_SCAN }

sealed interface MetricValue {
    /** [approx]: an estimate, written with «≈» (the tank litres while the curve is not confident). */
    data class Num(val v: Double, val approx: Boolean = false) : MetricValue
    data class Code(val v: Int) : MetricValue
    data class Flag(val on: Boolean) : MetricValue
    data class Span(val min: Double?, val avg: Double?, val max: Double?) : MetricValue
    /** Fixed positions: 4 (FL, FR, RL, RR) for wheels, doors, windows; 5 (FL, FR, RL, RM, RR) for seats. */
    data class Multi(val v: List<Double?>) : MetricValue
    data class Money(val v: Double, val currency: String) : MetricValue
}

data class MetricDef(
    val key: String,
    val group: MetricGroup,
    val kind: MetricKind,
    val availability: Availability = Availability.ALL,
    val graphable: Boolean = false,
    val scaleMin: Double? = null,
    val scaleMax: Double? = null,
    val collect: Collect? = null,
)

const val VIEW_NUMBER = "number"
const val VIEW_GRAPH5 = "graph5"
const val VIEW_GRAPH15 = "graph15"
const val VIEW_GRAPH60 = "graph60"
const val VIEW_GAUGE = "gauge"
const val VIEW_BAR = "bar"
const val VIEW_RING = "ring"
const val VIEW_TACHO = "tacho"

private fun MetricDef.hasScale() = scaleMin != null && scaleMax != null

/** Views of a single-value brick's metric (no tachometer: a single brick has no dial). */
fun singleViews(def: MetricDef): List<String> = when (def.kind) {
    MetricKind.NUMBER -> buildList {
        add(VIEW_NUMBER)
        if (def.graphable) addAll(listOf(VIEW_GRAPH5, VIEW_GRAPH15, VIEW_GRAPH60))
        if (def.hasScale()) addAll(listOf(VIEW_GAUGE, VIEW_BAR, VIEW_RING))
    }
    MetricKind.SPAN -> listOf(VIEW_NUMBER, VIEW_BAR)
    MetricKind.STATE -> listOf(VIEW_NUMBER)
    MetricKind.MULTI -> listOf(VIEW_NUMBER)
}

/** Views of a metric in a group brick: no gauge; a tachometer for a metric with a [Tacho] scale. */
fun groupViews(def: MetricDef): List<String> =
    (singleViews(def) - VIEW_GAUGE) + listOfNotNull(VIEW_TACHO.takeIf { Tacho.scale(def.key) != null })

fun isGraphView(view: String): Boolean = view == VIEW_GRAPH5 || view == VIEW_GRAPH15 || view == VIEW_GRAPH60

/** Minutes of history a graph view shows; 0 for a view that is not a graph. */
fun graphMinutes(view: String): Int = when (view) {
    VIEW_GRAPH5 -> 5
    VIEW_GRAPH15 -> 15
    VIEW_GRAPH60 -> 60
    else -> 0
}

/** Views of a single-value brick at [size] (see [SizeProfile.singleViewScope]). */
fun singleViewsFor(def: MetricDef, size: BrickSize): List<String> = when (size.profile.singleViewScope) {
    SingleViewScope.NUMBER_ONLY -> listOf(VIEW_NUMBER)
    SingleViewScope.NUMBER_PLUS_GRAPHS -> listOf(VIEW_NUMBER) + singleViews(def).filter(::isGraphView)
    SingleViewScope.NO_GRAPHS -> singleViews(def).filterNot(::isGraphView)
    SingleViewScope.ALL -> singleViews(def)
}

object Metrics {
    @Suppress("LongParameterList") // a private catalog builder, defaults for most
    private fun m(
        key: String,
        group: MetricGroup,
        kind: MetricKind,
        graphable: Boolean = false,
        min: Double? = null,
        max: Double? = null,
        availability: Availability = Availability.ALL,
        collect: Collect? = null,
    ) = MetricDef(key, group, kind, availability, graphable, min, max, collect)

    private val N = MetricKind.NUMBER
    private val S = MetricKind.STATE
    private val B = MetricGroup.BATTERY
    private val C = MetricGroup.CLIMATE
    private val T = MetricGroup.TRIP
    private val P = MetricGroup.PHEV
    private val M = MetricKind.MULTI
    private val DIAG = Availability.CELL_DIAG
    private val RG = MetricGroup.RANGE
    private val D = MetricGroup.DRIVE
    private val Y = MetricGroup.TYRES
    private val BD = MetricGroup.BODY
    private val CB = MetricGroup.CABIN
    private val PE = MetricGroup.PERIOD
    private val H = MetricGroup.HEALTH
    private val CH = MetricGroup.CHARGING

    val ALL: List<MetricDef> = listOf(
        m("bat.soc", B, N, true, 0.0, 100.0),
        m("bat.power", B, N, true, -100.0, 200.0),
        m("bat.temp", B, MetricKind.SPAN, false, -20.0, 60.0),
        m("bat.remain", B, N, true),
        m("bat.soh", B, N, false, 0.0, 100.0),
        m("bat.cellDelta", B, N, true, 0.0, 100.0),
        m("bat.voltage", B, N, true),
        m("bat.current", B, N, true),
        m("bat.insulation", B, N),
        m("bat.maxCharge", B, N),
        m("bat.maxDischarge", B, N),
        m("bat.toFull", B, N),
        m("bat.diagSpread", B, N, false, 0.0, 100.0, DIAG, Collect.CELLS),
        m("bat.diagProbes", B, MetricKind.SPAN, false, -20.0, 60.0, DIAG, Collect.CELLS),
        m("range.real", RG, N),
        m("range.realEv", RG, N, availability = Availability.PHEV),
        m("range.realFuel", RG, N, availability = Availability.PHEV),
        m("range.car", RG, N),
        m("range.consumption", RG, N, false, 0.0, 40.0),
        m("range.fuel", RG, N, availability = Availability.PHEV),
        m("range.total", RG, N, availability = Availability.PHEV),
        // what is left, beside the distances (owner 2026-12-20): the pack's charge and kWh, the tank's percent and litres
        m("range.batPct", RG, N, true, 0.0, 100.0),
        m("range.batKwh", RG, N, true),
        m("range.fuelPct", RG, N, true, 0.0, 100.0, Availability.PHEV),
        m("range.fuelL", RG, N, availability = Availability.PHEV),
        m("range.batToFull", RG, N),
        m("range.fuelToFull", RG, N, availability = Availability.PHEV),
        m("climate.inside", C, N, true, -20.0, 50.0),
        m("climate.outside", C, N, true, -40.0, 50.0),
        m("climate.set", C, N, false, 16.0, 32.0),
        m("climate.ac", C, S),
        m("climate.auto", C, S),
        m("climate.fan", C, N, false, 0.0, 7.0),
        m("climate.recirc", C, S),
        m("climate.defrost", C, S),
        m("climate.compressor", C, N, true, 0.0, 8.0),
        m("climate.seatHeatD", C, N, false, 0.0, 5.0),
        m("climate.seatHeatP", C, N, false, 0.0, 5.0),
        m("climate.seatVentD", C, N, false, 0.0, 5.0),
        m("climate.seatVentP", C, N, false, 0.0, 5.0),
        m("trip.km", T, N),
        m("trip.kwh", T, N),
        m("trip.consumption", T, N, false, 0.0, 40.0),
        m("trip.fuel", T, N, availability = Availability.PHEV),
        m("trip.duration", T, N),
        m("trip.avgSpeed", T, N),
        m("trip.cost", T, N, availability = Availability.EV),
        m("drive.speed", D, N, true, 0.0, 200.0),
        m("drive.gear", D, S),
        m("drive.mode", D, S),
        m("drive.power", D, N, true, -100.0, 300.0),
        m("drive.split", D, N, false, 0.0, 100.0),
        m("drive.rpmFront", D, N, true, 0.0, 16000.0),
        m("drive.rpmRear", D, N, true, 0.0, 16000.0),
        m("drive.motorTempF", D, N, false, -20.0, 150.0),
        m("drive.motorTempR", D, N, false, -20.0, 150.0),
        m("drive.invTempF", D, N, false, -20.0, 150.0),
        m("drive.invTempR", D, N, false, -20.0, 150.0),
        m("drive.accel", D, N, true, 0.0, 100.0),
        m("drive.brake", D, N, false, 0.0, 100.0),
        m("tyre.pressure", Y, M),
        m("tyre.temp", Y, M),
        m("body.lock", BD, S),
        m("body.doors", BD, M),
        m("body.trunk", BD, S),
        m("body.frunk", BD, S),
        m("body.windows", BD, M),
        m("body.sunroof", BD, N, false, 0.0, 100.0),
        m("body.hood", BD, S),
        m("cabin.belts", CB, M),
        m("cabin.seats", CB, M),
        m("cabin.lowBeam", CB, S),
        m("cabin.highBeam", CB, S),
        m("cabin.drl", CB, S),
        m("cabin.wipers", CB, S),
        m("period.todayKm", PE, N),
        m("period.cost", PE, N),
        m("period.km", PE, N),
        m("period.kwh100", PE, N, false, 0.0, 40.0),
        m("period.fuel", PE, N, availability = Availability.PHEV),
        m("period.trips", PE, N),
        m("health.v12", H, N, true, 10.0, 16.0),
        m("health.errors", H, N, collect = Collect.DTC_SCAN),
        m("health.keyBattery", H, S),
        m("health.alerts", H, N),
        m("charge.power", CH, N, true, 0.0, 250.0),
        m("charge.soc", CH, N, false, 0.0, 100.0),
        m("charge.gained", CH, N),
        m("charge.duration", CH, N),
        m("charge.cost", CH, N),
        m("phev.fuel", P, N, true, 0.0, 100.0, Availability.PHEV),
        m("phev.fuelLitres", P, N, availability = Availability.PHEV),
        m("phev.fuelToFull", P, N, availability = Availability.PHEV),
        m("phev.mode", P, S, availability = Availability.PHEV),
        m("phev.rpm", P, N, true, 0.0, 6000.0, Availability.PHEV),
        m("phev.fuelRange", P, N, availability = Availability.PHEV),
        m("phev.fuelTotal", P, N, availability = Availability.PHEV),
        m("phev.kmEv", P, N, availability = Availability.PHEV),
        m("phev.kmHev", P, N, availability = Availability.PHEV),
        m("phev.evShare", P, N, false, 0.0, 100.0, Availability.PHEV),
        m("phev.coolant", P, N, availability = Availability.PHEV),
        m("phev.fuelTrip", P, N, availability = Availability.PHEV),
        m("phev.fuelWeek", P, N, availability = Availability.PHEV),
    )

    private val index = ALL.associateBy { it.key }

    fun byKey(key: String): MetricDef? = index[key]

    fun available(def: MetricDef, isPhev: Boolean, cellDiag: Boolean): Boolean = when (def.availability) {
        Availability.ALL -> true
        Availability.PHEV -> isPhev
        Availability.EV -> !isPhev
        Availability.CELL_DIAG -> cellDiag
    }
}
