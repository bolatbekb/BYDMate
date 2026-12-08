package com.bydmate.app.fork.range

import kotlin.math.roundToInt

/** Difference of two forecasts by part and total, km; [pct] = total vs the base total, %. null = unknown. */
data class RangeDelta(val evKm: Int?, val fuelKm: Int?, val totalKm: Int?, val pct: Int?)

/**
 * Both variants' forecasts and the car's own numbers, with the divergences the table shows. [recent] = the forecast
 * by the car's own recent 50-km consumption alone (our capacity, ≤ the car); null when the car gives none.
 */
data class RangeComparison(val a: RealRange, val b: RealRange, val car: RealRange, val recent: RealRange? = null) {
    val aVsCar: RangeDelta get() = RangeCompare.delta(a, car)
    val bVsCar: RangeDelta get() = RangeCompare.delta(b, car)
    val bVsA: RangeDelta get() = RangeCompare.delta(b, a)
    val recentVsCar: RangeDelta? get() = recent?.let { RangeCompare.delta(it, car) }
}

/** The «Прогноз запаса хода» comparison: [RealRangePredictor] run with A's and with B's values. Pure, fork-owned. */
object RangeCompare {
    private const val PERCENT = 100.0

    @Suppress("LongParameterList") // the same independent live inputs as RealRangePredictor.compute
    fun compute(
        raw: ConsumptionModel,
        soc: Int?,
        fuelPercent: Int?,
        capacityKwh: Double?,
        tankL: Double?,
        carEvKm: Int?,
        carFuelKm: Int?,
        floorSoc: Int,
        recent: RecentConsumption = RecentConsumption.NONE,
    ): RangeComparison {
        fun run(m: ConsumptionModel) =
            RealRangePredictor.compute(m, soc, fuelPercent, capacityKwh, tankL, carEvKm, carFuelKm, floorSoc)
        return RangeComparison(
            a = run(raw.forVariant(RangeVariant.A)),
            b = run(raw.forVariant(RangeVariant.B)),
            car = car(carEvKm, carFuelKm),
            recent = recentRow(recent) { run(it) },
        )
    }

    /**
     * The row of the car's own recent consumption alone: [RecentBlend] on an empty history (so the rate is the car's
     * and the confidence full), run through the same predictor. A part the car gives no recent value for stays null
     * (not the car's projection), so the row never pretends to know it. Null when neither part is known.
     */
    private fun recentRow(recent: RecentConsumption, run: (ConsumptionModel) -> RealRange): RealRange? {
        val evKnown = (recent.electricKwh100 ?: 0.0) > 0.0
        val fuelKnown = (recent.fuelL100 ?: 0.0) > 0.0
        if (!evKnown && !fuelKnown) return null
        val r = run(RecentBlend.apply(ConsumptionModel(), recent))
        val ev = r.evKm?.takeIf { evKnown }
        val fuel = r.fuelKm?.takeIf { fuelKnown }
        return RealRange(ev, fuel, if (ev != null || fuel != null) (ev ?: 0) + (fuel ?: 0) else null)
    }

    /** The car's own numbers as a row (total = the known parts). */
    fun car(evKm: Int?, fuelKm: Int?): RealRange =
        RealRange(evKm, fuelKm, if (evKm != null || fuelKm != null) (evKm ?: 0) + (fuelKm ?: 0) else null)

    /** [x] − [base] by column; the percent is of the totals (null when the base total is unknown or 0). */
    fun delta(x: RealRange, base: RealRange): RangeDelta {
        val total = minus(x.totalKm, base.totalKm)
        val pct = if (total != null && base.totalKm != null && base.totalKm != 0) {
            (total * PERCENT / base.totalKm).roundToInt()
        } else {
            null
        }
        return RangeDelta(minus(x.evKm, base.evKm), minus(x.fuelKm, base.fuelKm), total, pct)
    }

    private fun minus(a: Int?, b: Int?): Int? = if (a != null && b != null) a - b else null

    /**
     * The trip log's forecast line fields: `at=start A ev=.. fuel=.. total=.. | B ev=.. … | car ev=.. …` (numbers
     * only; the keys carry the separators so the plain event writer prints the line as is).
     */
    fun logFields(at: String, c: RangeComparison): List<Pair<String, Any?>> =
        listOf("at" to at) + part("A ev", c.a) + part("| B ev", c.b) + part("| car ev", c.car)

    private fun part(evKey: String, r: RealRange): List<Pair<String, Any?>> =
        listOf(evKey to r.evKm, "fuel" to r.fuelKm, "total" to r.totalKm)
}
