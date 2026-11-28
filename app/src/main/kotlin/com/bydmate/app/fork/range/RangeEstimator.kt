package com.bydmate.app.fork.range

/**
 * The driver's actual consumption, learned from trip history. All fields null/zero until enough
 * trips arrive; [evKmSeen]/[iceKmSeen] are the trusted km behind each estimate (drive the
 * confidence weight in [RealRangePredictor]). Fork-owned.
 */
data class ConsumptionModel(
    val kwhPerKm: Double? = null,
    val lPerKm: Double? = null,
    val evKmSeen: Double = 0.0,
    val iceKmSeen: Double = 0.0,
)

/** One trip's consumption inputs — a subset of the persisted trip row (TripEntity). */
data class TripConsumption(
    val distanceKm: Double?,
    val kwhConsumed: Double?,
    val fuelLiters: Double?,
    val hevKm: Double?,
)

/**
 * Folds trip history into a [ConsumptionModel] with a distance-weighted EWMA. A pure-electric trip
 * (no engine km) feeds the kWh/km estimate; a trip that ran the engine feeds the L/km estimate from
 * its engine km. Outlier consumption and the old trip format (unknown [TripConsumption.hevKm]) are
 * skipped. Constants are calibrated on real logs (see the plan); they live here with this note.
 */
object RangeEstimator {
    /** EWMA memory, km. Smaller = adapts faster to recent trips; a trip ≫ TAU almost replaces the estimate. */
    const val TAU_KM = 120.0
    const val MIN_KM = 1.0
    const val HEV_KM_EPS = 0.5
    val KWH_PER_KM = 0.05..0.60
    val L_PER_KM = 0.03..0.25

    fun foldTrip(m: ConsumptionModel, t: TripConsumption): ConsumptionModel {
        val km = t.distanceKm
        val hev = t.hevKm
        if (km == null || hev == null) return m // old format / unknown split → skip
        if (hev <= HEV_KM_EPS) {
            // Pure-electric trip: all km electric, battery drained → a clean kWh/km sample.
            val kwh = t.kwhConsumed
            if (km > MIN_KM && kwh != null && kwh > 0.0) {
                val sample = kwh / km
                if (sample in KWH_PER_KM) {
                    val alpha = km / (km + TAU_KM)
                    val next = m.kwhPerKm?.let { it + (sample - it) * alpha } ?: sample
                    return m.copy(kwhPerKm = next, evKmSeen = m.evKmSeen + km)
                }
            }
            return m
        }
        // Engine ran → fuel sample over the engine km.
        val litres = t.fuelLiters
        if (hev > MIN_KM && litres != null && litres > 0.0) {
            val sample = litres / hev
            if (sample in L_PER_KM) {
                val alpha = hev / (hev + TAU_KM)
                val next = m.lPerKm?.let { it + (sample - it) * alpha } ?: sample
                return m.copy(lPerKm = next, iceKmSeen = m.iceKmSeen + hev)
            }
        }
        return m
    }

    fun fromTrips(trips: List<TripConsumption>): ConsumptionModel =
        trips.fold(ConsumptionModel()) { m, t -> foldTrip(m, t) }
}
