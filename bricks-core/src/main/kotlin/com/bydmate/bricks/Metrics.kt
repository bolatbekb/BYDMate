package com.bydmate.bricks

enum class MetricGroup { BATTERY, RANGE, PHEV, CLIMATE, DRIVE, TYRES, BODY, CABIN, TRIP, PERIOD, HEALTH, CHARGING }

/** SPAN = min/avg/max. */
enum class MetricKind { NUMBER, STATE, SPAN }

enum class Availability { ALL, PHEV, LEOPARD5, COLLECTED }

sealed interface MetricValue {
    data class Num(val v: Double) : MetricValue
    data class Code(val v: Int) : MetricValue
    data class Flag(val on: Boolean) : MetricValue
    data class Span(val min: Double?, val avg: Double?, val max: Double?) : MetricValue
}

data class MetricDef(
    val key: String,
    val group: MetricGroup,
    val kind: MetricKind,
    val availability: Availability = Availability.ALL,
    val graphable: Boolean = false,
    val scaleMin: Double? = null,
    val scaleMax: Double? = null,
)

const val VIEW_NUMBER = "number"
const val VIEW_GRAPH5 = "graph5"
const val VIEW_GRAPH15 = "graph15"
const val VIEW_GRAPH60 = "graph60"
const val VIEW_GAUGE = "gauge"
const val VIEW_BAR = "bar"
const val VIEW_RING = "ring"

private fun MetricDef.hasScale() = scaleMin != null && scaleMax != null

fun singleViews(def: MetricDef): List<String> = when (def.kind) {
    MetricKind.NUMBER -> buildList {
        add(VIEW_NUMBER)
        if (def.graphable) addAll(listOf(VIEW_GRAPH5, VIEW_GRAPH15, VIEW_GRAPH60))
        if (def.hasScale()) addAll(listOf(VIEW_GAUGE, VIEW_BAR, VIEW_RING))
    }
    MetricKind.SPAN -> listOf(VIEW_NUMBER, VIEW_BAR)
    MetricKind.STATE -> listOf(VIEW_NUMBER)
}

fun groupViews(def: MetricDef): List<String> = singleViews(def) - VIEW_GAUGE

fun isGraphView(view: String): Boolean = view == VIEW_GRAPH5 || view == VIEW_GRAPH15 || view == VIEW_GRAPH60

/** Minutes of history a graph view shows; 0 for a view that is not a graph. */
fun graphMinutes(view: String): Int = when (view) {
    VIEW_GRAPH5 -> 5
    VIEW_GRAPH15 -> 15
    VIEW_GRAPH60 -> 60
    else -> 0
}

/** Views of a single-value brick at [size]: 1x1 and 2x1 a number only, 3x1 number + graphs, S and 4x2 no graphs. */
fun singleViewsFor(def: MetricDef, size: BrickSize): List<String> = when (size) {
    BrickSize.C1x1, BrickSize.C2x1 -> listOf(VIEW_NUMBER)
    BrickSize.C3x1 -> listOf(VIEW_NUMBER) + singleViews(def).filter(::isGraphView)
    BrickSize.S, BrickSize.C4x2 -> singleViews(def).filterNot(::isGraphView)
    else -> singleViews(def)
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
    ) = MetricDef(key, group, kind, availability, graphable, min, max)

    private val N = MetricKind.NUMBER
    private val S = MetricKind.STATE
    private val B = MetricGroup.BATTERY
    private val C = MetricGroup.CLIMATE
    private val T = MetricGroup.TRIP
    private val P = MetricGroup.PHEV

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
        m("climate.inside", C, N, true, -20.0, 50.0),
        m("climate.outside", C, N, true, -40.0, 50.0),
        m("climate.set", C, N, false, 16.0, 32.0),
        m("climate.ac", C, S),
        m("climate.auto", C, S),
        m("climate.fan", C, N, false, 0.0, 7.0),
        m("climate.recirc", C, S),
        m("climate.defrost", C, S),
        m("climate.compressor", C, N, true, 0.0, 8.0),
        m("trip.km", T, N),
        m("trip.kwh", T, N),
        m("trip.consumption", T, N, false, 0.0, 40.0),
        m("trip.duration", T, N),
        m("trip.avgSpeed", T, N),
        m("drive.speed", MetricGroup.DRIVE, N, true, 0.0, 200.0),
        m("phev.fuel", P, N, true, 0.0, 100.0, Availability.PHEV),
        m("phev.mode", P, S, availability = Availability.PHEV),
        m("phev.rpm", P, N, true, 0.0, 6000.0, Availability.PHEV),
        m("phev.fuelRange", P, N, availability = Availability.PHEV),
        m("phev.fuelTotal", P, N, availability = Availability.PHEV),
        m("phev.kmEv", P, N, availability = Availability.PHEV),
        m("phev.kmHev", P, N, availability = Availability.PHEV),
        m("phev.evShare", P, N, false, 0.0, 100.0, Availability.PHEV),
    )

    private val index = ALL.associateBy { it.key }

    fun byKey(key: String): MetricDef? = index[key]

    fun available(def: MetricDef, isPhev: Boolean, leopard5: Boolean): Boolean = when (def.availability) {
        Availability.ALL -> true
        Availability.PHEV -> isPhev
        Availability.LEOPARD5 -> leopard5
        Availability.COLLECTED -> true
    }
}
