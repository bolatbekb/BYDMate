package com.bydmate.app.fork.range

import kotlin.math.roundToInt

/** Honest remaining range, by part and total; null where it cannot be known. Fork-owned. */
data class RealRange(val evKm: Int?, val fuelKm: Int?, val totalKm: Int?)

/**
 * Usable capacity after wear: nominal × SoH when a plausible SoH (1..100 %) is known, else the nominal
 * itself. The one place SoH enters an energy estimate, shared by every theme's pack-kWh helper.
 */
fun usableCapacityKwh(capacityKwh: Double?, sohPct: Double? = null): Double? =
    capacityKwh?.takeIf { it > 0.0 }?.let { c -> sohPct?.takeIf { it in 1.0..100.0 }?.let { c * it / 100.0 } ?: c }

/** Energy in the pack at a given SOC, kWh (null if unknown) — the battery analogue of litres in a tank. */
fun kwhFromPercent(percent: Int?, capacityKwh: Double?, sohPct: Double? = null): Int? {
    if (percent == null) return null
    val usable = usableCapacityKwh(capacityKwh, sohPct) ?: return null
    return (percent / 100.0 * usable).roundToInt()
}

/**
 * Blends the car's (optimistic) range with the history-based estimate by a confidence weight that
 * grows with km driven, never exceeding the car's number (owner: our forecast ≤ the car's). On a
 * hybrid the battery keeps a reserve under the engine ([floorSoc]); a near-empty tank releases it.
 */
object RealRangePredictor {
    /** Confidence reaches 1.0 after this many trusted km of that energy type. */
    const val FULL_CONFIDENCE_KM = 400.0

    /** At or below this fuel %, the engine can no longer back up the pack → battery reserve releases. */
    const val EMPTY_TANK_PCT = 3

    @Suppress("LongParameterList") // all inputs are independent live values from the car / settings
    fun compute(
        model: ConsumptionModel,
        soc: Int?,
        fuelPercent: Int?,
        capacityKwh: Double?,
        tankL: Double?,
        carEvKm: Int?,
        carFuelKm: Int?,
        floorSoc: Int,
    ): RealRange {
        val effFloor = if (fuelPercent != null && fuelPercent <= EMPTY_TANK_PCT) 0 else floorSoc
        val evKm = clampToCar(
            blend(carEvKm, histEvKm(model.kwhPerKm, soc, capacityKwh, effFloor), weight(model.evKmSeen)), carEvKm,
        )
        val fuelKm = clampToCar(
            blend(carFuelKm, histFuelKm(model.lPerKm, fuelPercent, tankL), weight(model.iceKmSeen)), carFuelKm,
        )
        val totalKm = if (evKm != null || fuelKm != null) (evKm ?: 0) + (fuelKm ?: 0) else null
        return RealRange(evKm, fuelKm, totalKm)
    }

    private fun weight(kmSeen: Double): Double = (kmSeen / FULL_CONFIDENCE_KM).coerceAtMost(1.0)

    private fun histEvKm(kwhPerKm: Double?, soc: Int?, capacityKwh: Double?, effFloor: Int): Double? {
        if (kwhPerKm == null || kwhPerKm <= 0.0) return null
        if (soc == null || capacityKwh == null || capacityKwh <= 0.0) return null
        val usable = (soc - effFloor).coerceAtLeast(0) / 100.0
        return capacityKwh * usable / kwhPerKm
    }

    private fun histFuelKm(lPerKm: Double?, fuelPercent: Int?, tankL: Double?): Double? {
        if (lPerKm == null || lPerKm <= 0.0) return null
        if (fuelPercent == null || tankL == null) return null
        return fuelPercent / 100.0 * tankL / lPerKm
    }

    /** machine·(1−w) + history·w; no history → the car's number; no car → history alone. */
    private fun blend(car: Int?, hist: Double?, w: Double): Int? = when {
        hist == null -> car
        car == null -> hist.roundToInt()
        else -> (car * (1 - w) + hist * w).roundToInt()
    }

    /** Never above the car's forecast. */
    private fun clampToCar(v: Int?, car: Int?): Int? = when {
        v == null -> null
        car == null -> v
        else -> minOf(v, car)
    }
}
