package com.bydmate.bricks

import kotlin.math.abs

private const val CURVE_TANK_TOLERANCE_L = 0.01

/**
 * Litres in the tank at [percent] of [tankL]; null without either or with a tank of no size.
 * By the learned [curve] when given and built for this [tankL], linear (`tankL × % / 100`) otherwise.
 */
fun tankLitres(percent: Int?, tankL: Double?, curve: TankCurve? = null): Double? {
    if (percent == null || tankL == null || tankL <= 0.0) return null
    val c = matching(curve, tankL)
    return c?.litresAt(percent) ?: (tankL * percent.coerceIn(0, 100) / 100.0)
}

/** Litres that still fit before the tank is full: [tankL] less [tankLitres]. */
fun tankToFull(percent: Int?, tankL: Double?, curve: TankCurve? = null): Double? =
    tankLitres(percent, tankL, curve)?.let { tankL!! - it }

/** [curve] unless it is stale (built for another tank volume). */
private fun matching(curve: TankCurve?, tankL: Double): TankCurve? =
    curve?.takeIf { abs(it.tankL - tankL) <= CURVE_TANK_TOLERANCE_L }
