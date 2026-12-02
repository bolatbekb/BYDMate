package com.bydmate.bricks

/**
 * Litres in the tank at [percent] of [tankL]; null without either or with a tank of no size.
 * By the learned [curve] when given, linear (`tankL × % / 100`) otherwise.
 */
fun tankLitres(percent: Int?, tankL: Double?, curve: TankCurve? = null): Double? = when {
    percent == null || tankL == null || tankL <= 0.0 -> null
    curve != null -> curve.litresAt(percent)
    else -> tankL * percent.coerceIn(0, 100) / 100.0
}

/** Litres that still fit before the tank is full: the tank volume less [tankLitres]. */
fun tankToFull(percent: Int?, tankL: Double?, curve: TankCurve? = null): Double? =
    tankLitres(percent, tankL, curve)?.let { (curve?.tankL ?: tankL!!) - it }
