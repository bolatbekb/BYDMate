package com.bydmate.bricks

/** Round-dial scale: [labelDiv] divides tick labels (1000 → «×1000» on the dial). */
data class TachoScale(val min: Double, val max: Double, val redFrom: Double?, val majorStep: Double, val labelDiv: Int)

object Tacho {
    const val SWEEP_DEG = 240f
    const val START_DEG = 150f

    private val motor = TachoScale(0.0, 16000.0, 14000.0, 2000.0, 1000)
    private val scales: Map<String, TachoScale> = mapOf(
        "drive.speed" to TachoScale(0.0, 200.0, null, 20.0, 1),
        "phev.rpm" to TachoScale(0.0, 6000.0, 5000.0, 1000.0, 1000),
        "drive.rpmFront" to motor,
        "drive.rpmRear" to motor,
    )

    fun scale(key: String): TachoScale? = scales[key]

    /** Needle position 0..1, clamped; no value → 0. */
    fun fraction(s: TachoScale, v: Double?): Float {
        if (v == null || v.isNaN()) return 0f
        return ((v - s.min) / (s.max - s.min)).coerceIn(0.0, 1.0).toFloat()
    }

    fun majorTicks(s: TachoScale): List<Double> {
        val n = Math.round((s.max - s.min) / s.majorStep).toInt()
        return (0..n).map { s.min + it * s.majorStep }
    }
}

private const val MIN_TRIP_KM = 3.0

/** Litres per 100 km of the current trip; null until the trip has [MIN_TRIP_KM], or on a negative delta. */
fun fuelPer100(startL: Double?, nowL: Double?, km: Double?): Double? {
    if (startL == null || nowL == null || km == null || km < MIN_TRIP_KM) return null
    val delta = nowL - startL
    return if (delta < 0) null else delta / km * 100.0
}
