package com.bydmate.bricks

/** Litres in the tank at [percent] of [tankL]; null without either or with a tank of no size. */
fun tankLitres(percent: Int?, tankL: Double?): Double? =
    if (percent == null || tankL == null || tankL <= 0.0) null else tankL * percent.coerceIn(0, 100) / 100.0

/** Litres that still fit before the tank is full: [tankL] less [tankLitres]. */
fun tankToFull(percent: Int?, tankL: Double?): Double? = tankLitres(percent, tankL)?.let { tankL!! - it }
