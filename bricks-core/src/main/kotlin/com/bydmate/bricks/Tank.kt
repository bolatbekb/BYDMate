package com.bydmate.bricks

import kotlin.math.abs

private const val CURVE_TANK_TOLERANCE_L = 0.01

/** Written before a tank value that is an estimate (no confident curve where it reads). */
const val APPROX_MARK = "≈"

/**
 * Litres in the tank at [percent] of [tankL]; null without either or with a tank of no size.
 * By the learned [curve] when given and built for this [tankL], linear (`tankL × % / 100`) otherwise.
 */
fun tankLitres(percent: Int?, tankL: Double?, curve: TankCurve? = null): Double? {
    if (percent == null || tankL == null || tankL <= 0.0) return null
    val c = tankCurveFor(curve, tankL)
    return c?.litresAt(percent) ?: (tankL * percent.coerceIn(0, 100) / 100.0)
}

/** Litres that still fit before the tank is full: [tankL] less [tankLitres], never below zero. */
fun tankToFull(percent: Int?, tankL: Double?, curve: TankCurve? = null): Double? =
    tankLitres(percent, tankL, curve)?.let { (tankL!! - it).coerceAtLeast(0.0) }

/** [curve] unless it is stale (built for another tank volume) or there is no [tankL]. */
fun tankCurveFor(curve: TankCurve?, tankL: Double?): TankCurve? =
    if (tankL == null) null else curve?.takeIf { abs(it.tankL - tankL) <= CURVE_TANK_TOLERANCE_L }

/**
 * True when the litres at [percent] are an estimate, shown with [APPROX_MARK]: no curve for this [tankL]
 * (none yet, or a stale one — then the numbers are linear), or its bin at [percent] is not yet confident.
 */
fun tankApprox(percent: Int, tankL: Double?, curve: TankCurve?): Boolean =
    tankCurveFor(curve, tankL)?.confidentAt(percent) != true

/** [APPROX_MARK] when the litres at [percent] are an estimate ([tankApprox]), else nothing. */
fun tankApproxMark(percent: Int, tankL: Double?, curve: TankCurve?): String =
    if (tankApprox(percent, tankL, curve)) APPROX_MARK else ""
