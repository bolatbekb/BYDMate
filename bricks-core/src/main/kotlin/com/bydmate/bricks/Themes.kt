package com.bydmate.bricks

sealed interface MultiSummary {
    data class Range(val min: Double, val max: Double) : MultiSummary
    data class Count(val n: Int) : MultiSummary
}

/** Number text of a MULTI metric; null when no position is known or the key is not a multi metric. */
fun multiSummary(key: String, v: MetricValue.Multi): MultiSummary? {
    val known = v.v.filterNotNull()
    if (known.isEmpty()) return null
    return when {
        key.startsWith("tyre.") -> MultiSummary.Range(known.min(), known.max())
        key == "body.doors" || key == "cabin.seats" -> MultiSummary.Count(known.count { it == 1.0 })
        key == "body.windows" -> MultiSummary.Count(known.count { it > 0.0 })
        key == "cabin.belts" -> MultiSummary.Count(known.count { it == 0.0 })
        else -> null
    }
}

/** Ruling 8: FL, FR, RL, RM, RR. The driver counts as is; others only when occupancy is 2. */
fun beltSeats(belts: List<Int?>, occupancy: List<Int?>): List<Double?> =
    List(5) { i ->
        val b = belts.getOrNull(i)?.toDouble()
        if (i == 0 || occupancy.getOrNull(i) == 2) b else null
    }

enum class SeatState { EMPTY, OCCUPIED, BUCKLED, UNBUCKLED, UNKNOWN }

fun seatState(belt: Double?, seat: Double?): SeatState = when {
    belt == 1.0 -> SeatState.BUCKLED
    belt == 0.0 -> SeatState.UNBUCKLED
    seat == 0.0 -> SeatState.EMPTY
    seat != null -> SeatState.OCCUPIED
    else -> SeatState.UNKNOWN
}

/** Open doors + trunk + frunk + hood; null when all four are unknown. */
fun bodyOpen(values: Map<String, MetricValue?>): Int? {
    var sum = 0
    var any = false
    (values["body.doors"] as? MetricValue.Multi)?.v?.filterNotNull()?.takeIf { it.isNotEmpty() }?.let {
        any = true; sum += it.count { d -> d == 1.0 }
    }
    for (k in listOf("body.trunk", "body.frunk", "body.hood")) {
        (values[k] as? MetricValue.Flag)?.let { any = true; if (it.on) sum++ }
    }
    return if (any) sum else null
}

/**
 * errors + alerts + (key battery low ? 1 : 0). 0 («all fine») is returned only when the module-error scan
 * (health.errors) is known; with errors unknown and nothing known wrong the answer is null.
 */
fun healthProblems(values: Map<String, MetricValue?>): Int? {
    val e = (values["health.errors"] as? MetricValue.Num)?.v
    val a = (values["health.alerts"] as? MetricValue.Num)?.v
    val k = (values["health.keyBattery"] as? MetricValue.Flag)?.on
    val total = (e?.toInt() ?: 0) + (a?.toInt() ?: 0) + (if (k == true) 1 else 0)
    return if (e != null || total > 0) total else null
}

/** Ruling 5: EV only, needs kWh and a positive rate. */
fun tripCost(kwh: Double?, rate: Double?, isPhev: Boolean): Double? {
    if (isPhev) return null
    if (kwh == null || rate == null || rate <= 0.0) return null
    return maxOf(kwh, 0.0) * rate
}

enum class SchemaPart { GROUP, SUMMARY, SCHEMA }
data class SchemaShow(val part: SchemaPart, val more: Boolean)

/** Ruling 12. Any typeId other than "tyres" (body, cabin) takes the door/seat table. */
fun schemaShow(typeId: String, size: BrickSize): SchemaShow {
    val tyres = typeId == "tyres"
    return when (size) {
        BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1 -> SchemaShow(SchemaPart.GROUP, false)
        BrickSize.S, BrickSize.C4x2 ->
            if (tyres) SchemaShow(SchemaPart.SCHEMA, false) else SchemaShow(SchemaPart.SUMMARY, false)
        BrickSize.C3x3, BrickSize.M, BrickSize.C3x4 -> SchemaShow(SchemaPart.SCHEMA, tyres)
        BrickSize.C4x4, BrickSize.L -> SchemaShow(SchemaPart.SCHEMA, true)
    }
}

data class PanelShow(val cells: Int, val week: Boolean, val lines: Int)

fun periodShow(size: BrickSize): PanelShow? = when (size) {
    BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1 -> null
    BrickSize.S -> PanelShow(3, false, 0)
    BrickSize.C4x2 -> PanelShow(4, false, 0)
    BrickSize.C3x3 -> PanelShow(2, true, 0)
    BrickSize.M -> PanelShow(3, true, 0)
    BrickSize.C3x4 -> PanelShow(2, true, 3)
    BrickSize.C4x4 -> PanelShow(3, true, 3)
    BrickSize.L -> PanelShow(4, true, 5)
}

fun healthShow(size: BrickSize): PanelShow? = when (size) {
    BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1 -> null
    BrickSize.S -> PanelShow(2, false, 0)
    BrickSize.C4x2 -> PanelShow(3, false, 0)
    BrickSize.C3x3 -> PanelShow(3, false, 0)
    BrickSize.M -> PanelShow(4, false, 0)
    BrickSize.C3x4 -> PanelShow(3, false, 3)
    BrickSize.C4x4 -> PanelShow(4, false, 3)
    BrickSize.L -> PanelShow(4, false, 5)
}
