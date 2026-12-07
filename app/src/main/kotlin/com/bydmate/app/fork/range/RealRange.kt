package com.bydmate.app.fork.range

import kotlin.math.abs
import kotlin.math.ceil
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
fun energyFromSocKwh(percent: Int?, capacityKwh: Double?, sohPct: Double? = null): Int? {
    if (percent == null) return null
    val usable = usableCapacityKwh(capacityKwh, sohPct) ?: return null
    return (percent / 100.0 * usable).roundToInt()
}

/**
 * Energy in the pack, kWh: the BMS figure when it is a real positive reading (capped at the nominal
 * [capacityKwh]), else [socPercent] % of the SoH-adjusted usable capacity; null without either. The one place
 * both are reconciled, shared by every theme and the bricks. SoH shrinks only the derived estimate, never the
 * real BMS figure.
 */
fun packEnergyKwh(remainKwh: Double?, socPercent: Int?, capacityKwh: Double?, sohPct: Double? = null): Double? {
    remainKwh?.takeIf { it.isFinite() && it > 0.0 }?.let { return capacityKwh?.let { c -> it.coerceAtMost(c) } ?: it }
    val usable = usableCapacityKwh(capacityKwh, sohPct) ?: return null
    if (socPercent == null) return null
    return usable * socPercent.coerceIn(0, 100) / 100.0
}

/**
 * What is missing to full, never below zero: [packKwh] against the SoH-adjusted usable capacity (the same basis
 * as [packEnergyKwh]'s estimate), so a worn pack reads 0 at 100 %. No [sohPct] (or a degenerate capacity) keeps
 * the plain [capacity].
 */
fun energyToFullKwh(packKwh: Double?, capacity: Double?, sohPct: Double? = null): Double? {
    if (packKwh == null || capacity == null) return null
    val usable = usableCapacityKwh(capacity, sohPct) ?: capacity
    return (usable - packKwh).coerceAtLeast(0.0)
}

/**
 * Minutes to a full charge: (100−[socPercent])% of the SoH-adjusted usable capacity over [powerKw], else null
 * (not charging, full, no capacity, or negligible power). SOC is relative to the usable pack, so a worn battery's
 * ETA is shorter, not longer.
 */
fun chargeMinutesToFull(
    charging: Boolean,
    socPercent: Int?,
    capacityKwh: Double?,
    powerKw: Double?,
    sohPct: Double? = null,
): Int? {
    if (!charging || socPercent == null || socPercent >= 100) return null
    val usable = usableCapacityKwh(capacityKwh, sohPct) ?: return null
    if (powerKw == null || abs(powerKw) < 0.5) return null
    return ceil((100 - socPercent) / 100.0 * usable / abs(powerKw) * 60).toInt()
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
