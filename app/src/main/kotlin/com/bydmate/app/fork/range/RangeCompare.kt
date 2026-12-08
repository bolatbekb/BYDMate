package com.bydmate.app.fork.range

import kotlin.math.roundToInt

/** Difference of two forecasts by part and total, km; [pct] = total vs the base total, %. null = unknown. */
data class RangeDelta(val evKm: Int?, val fuelKm: Int?, val totalKm: Int?, val pct: Int?)

/**
 * The variants' forecasts and the car's own numbers, with the divergences the table shows. [c] = variant C: the
 * car's own recent 50-km consumption mixed into A's history (equals A while the car gives none); null only where a
 * comparison is rebuilt from an older record that has no C.
 */
data class RangeComparison(val a: RealRange, val b: RealRange, val car: RealRange, val c: RealRange? = null) {
    val aVsCar: RangeDelta get() = RangeCompare.delta(a, car)
    val bVsCar: RangeDelta get() = RangeCompare.delta(b, car)
    val cVsCar: RangeDelta? get() = c?.let { RangeCompare.delta(it, car) }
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
            // exactly what the home shows with C chosen
            c = run(RecentBlend.forHome(raw.forVariant(RangeVariant.C), recent, RangeVariant.C)),
        )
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
