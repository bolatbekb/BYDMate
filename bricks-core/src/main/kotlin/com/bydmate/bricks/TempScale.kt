package com.bydmate.bricks

/** Temperature band of a value on the fixed colour scale. */
enum class TempLevel { COLD, NORMAL, WARM, HOT }

/** Fixed temperature scale (°C) used to colour temperature numbers when the user set no rule. */
object TempScale {
    private class Bounds(val cold: Double, val warm: Double, val hot: Double)

    private val outside = Bounds(0.0, 28.0, 35.0)
    private val battery = Bounds(10.0, 35.0, 45.0)
    private val motor = Bounds(0.0, 90.0, 105.0)
    private val coolant = Bounds(40.0, 100.0, 110.0)
    private val tyre = Bounds(5.0, 60.0, 80.0)

    private val bounds: Map<String, Bounds> = mapOf(
        "climate.outside" to outside,
        "climate.inside" to outside,
        "bat.temp" to battery,
        "bat.diagProbes" to battery,
        "drive.motorTempF" to motor,
        "drive.motorTempR" to motor,
        "drive.invTempF" to motor,
        "drive.invTempR" to motor,
        "phev.coolant" to coolant,
        "tyre.temp" to tyre,
    )

    /** Level of [v] for [key]; null when the key has no scale or the value has no number. */
    fun level(key: String, v: MetricValue?): TempLevel? {
        val b = bounds[key] ?: return null
        val xs: List<Double?> = when (v) {
            is MetricValue.Num -> listOf(v.v)
            is MetricValue.Span ->
                if (v.min == null && v.max == null) listOf(v.avg) else listOf(v.min, v.max)
            is MetricValue.Multi -> v.v
            else -> return null
        }
        return xs.filterNotNull().map { of(b, it) }.maxByOrNull { rank(it) }
    }

    private fun of(b: Bounds, x: Double): TempLevel = when {
        x < b.cold -> TempLevel.COLD
        x >= b.hot -> TempLevel.HOT
        x >= b.warm -> TempLevel.WARM
        else -> TempLevel.NORMAL
    }

    private fun rank(l: TempLevel): Int = when (l) {
        TempLevel.HOT -> 3
        TempLevel.WARM -> 2
        TempLevel.COLD -> 1
        TempLevel.NORMAL -> 0
    }
}
