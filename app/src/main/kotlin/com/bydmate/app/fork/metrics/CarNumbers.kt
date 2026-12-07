package com.bydmate.app.fork.metrics

import com.bydmate.app.data.remote.DiParsData
import kotlin.math.abs
import kotlin.math.roundToInt

/** Below this sum of the two motor currents (A), the drive split is not shown. */
internal const val SPLIT_MIN_A = 0.1f

/**
 * The car's own range/share numbers, one source for `HomeData` and the tiles (no drift). These are the car's
 * figures, not the honest forecast — [MetricSources.energy] / RealRangePredictor own that.
 */

/** EV range the car reports, km: its own figure, else the live frame's, else the estimate. */
internal fun carRangeKm(i: MetricInputs): Int? =
    i.state.evRangeKm ?: i.live?.evRangeKm ?: i.state.estimatedRangeKm?.roundToInt()

/** Fuel range the car reports, km. */
internal fun fuelRangeKm(i: MetricInputs): Int? = i.state.fuelRangeKm ?: i.live?.fuelRangeKm

/** EV + fuel range, km; null when the car reports neither. */
internal fun totalRangeKm(i: MetricInputs): Int? {
    val ev = carRangeKm(i)
    val fuel = fuelRangeKm(i)
    return if (ev != null || fuel != null) (ev ?: 0) + (fuel ?: 0) else null
}

/** The front motor's share of the drive, 0..1; null when the motors are idle (current sum ≤ [SPLIT_MIN_A]). */
internal fun frontShare(l: DiParsData?): Double? {
    val mf = l?.motorCurrentFront?.let { abs(it) } ?: return null
    val mr = l.motorCurrentRear?.let { abs(it) } ?: return null
    return if (mf + mr > SPLIT_MIN_A) mf.toDouble() / (mf + mr) else null
}

/** A plausible Celsius temperature, or null for a sentinel / out-of-range reading (e.g. -10011, 65535). */
internal fun plausibleTempC(v: Int?): Int? = v?.takeIf { it in -60..250 }
