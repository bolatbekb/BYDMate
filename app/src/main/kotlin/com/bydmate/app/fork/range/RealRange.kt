package com.bydmate.app.fork.range

import kotlin.math.roundToInt

/** Honest remaining range, by part and total; null where it cannot be known. Fork-owned. */
data class RealRange(val evKm: Int?, val fuelKm: Int?, val totalKm: Int?)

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

        val histEv: Double? = run {
            val kpk = model.kwhPerKm
            if (soc == null || capacityKwh == null || capacityKwh <= 0.0 || kpk == null || kpk <= 0.0) return@run null
            val usable = (soc - effFloor).coerceAtLeast(0) / 100.0
            capacityKwh * usable / kpk
        }
        val wEv = (model.evKmSeen / FULL_CONFIDENCE_KM).coerceAtMost(1.0)
        val evKm = clampToCar(blend(carEvKm, histEv, wEv), carEvKm)

        val litresNow: Double? = if (fuelPercent != null && tankL != null) fuelPercent / 100.0 * tankL else null
        val histFuel: Double? = run {
            val lpk = model.lPerKm
            if (lpk == null || lpk <= 0.0 || litresNow == null) return@run null
            litresNow / lpk
        }
        val wFuel = (model.iceKmSeen / FULL_CONFIDENCE_KM).coerceAtMost(1.0)
        val fuelKm = clampToCar(blend(carFuelKm, histFuel, wFuel), carFuelKm)

        val totalKm = if (evKm != null || fuelKm != null) (evKm ?: 0) + (fuelKm ?: 0) else null
        return RealRange(evKm, fuelKm, totalKm)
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
