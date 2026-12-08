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
    /** Variant B (energy balance, [EnergyBalance]): litres per km on fuel; null while unknown. */
    val lPerKmB: Double? = null,
    /** Variant B's km on fuel behind [lPerKmB] (its confidence). */
    val iceKmSeenB: Double = 0.0,
    /**
     * Share of engine km over the newest ~50 km of trips ([RangeEstimator.engineShare50]); null while unknown. The
     * car counts its own «last 50 km» consumption over all those km, so variant C turns it per mode by this share.
     */
    val engineShare50: Double? = null,
)

/** One trip's consumption inputs — a subset of the persisted trip row (TripEntity). */
data class TripConsumption(
    val distanceKm: Double?,
    val kwhConsumed: Double?,
    val fuelLiters: Double?,
    val hevKm: Double?,
    /** Battery % at the start and the end (Variant B's energy balance). */
    val socStart: Int? = null,
    val socEnd: Int? = null,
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
        val km = t.distanceKm ?: return m
        val hev = t.hevKm ?: return m // old format / unknown split → skip
        return if (hev <= HEV_KM_EPS) foldElectric(m, km, t.kwhConsumed) else foldFuel(m, hev, t.fuelLiters)
    }

    /** Pure-electric trip: all km electric, battery drained → a clean kWh/km sample. */
    private fun foldElectric(m: ConsumptionModel, km: Double, kwh: Double?): ConsumptionModel {
        if (km <= MIN_KM || kwh == null || kwh <= 0.0) return m
        val sample = kwh / km
        if (sample !in KWH_PER_KM) return m
        val alpha = km / (km + TAU_KM)
        return m.copy(kwhPerKm = m.kwhPerKm?.let { it + (sample - it) * alpha } ?: sample, evKmSeen = m.evKmSeen + km)
    }

    /** Engine ran → fuel sample over the engine km. */
    private fun foldFuel(m: ConsumptionModel, hev: Double, litres: Double?): ConsumptionModel {
        if (hev <= MIN_KM || litres == null || litres <= 0.0) return m
        val sample = litres / hev
        if (sample !in L_PER_KM) return m
        val alpha = hev / (hev + TAU_KM)
        return m.copy(lPerKm = m.lPerKm?.let { it + (sample - it) * alpha } ?: sample, iceKmSeen = m.iceKmSeen + hev)
    }

    /**
     * Both variants from [trips] (oldest→newest): A by the EWMA above, B by [EnergyBalance] with A's kWh/km and the
     * battery [capacityKwh] (unknown capacity → B unknown).
     */
    fun fromTrips(trips: List<TripConsumption>, capacityKwh: Double? = null): ConsumptionModel {
        val a = trips.fold(ConsumptionModel()) { m, t -> foldTrip(m, t) }
        val b = EnergyBalance.estimate(trips, capacityKwh, a.kwhPerKm)
        return a.copy(lPerKmB = b.lPerKm, iceKmSeenB = b.kmFuel, engineShare50 = engineShare50(trips))
    }

    /** The car's own «last 50 km» window, km. */
    const val RECENT_WINDOW_KM = 50.0

    /** Fewer km of our own trips than this cannot stand for the car's 50 km. */
    const val RECENT_MIN_KM = 25.0

    /**
     * Engine km ÷ km over the newest trips (oldest→newest [trips]) until [RECENT_WINDOW_KM] is reached; trips without
     * the split are skipped, engine km rounded above the trip's own km count as the whole trip. Null below
     * [RECENT_MIN_KM]. The trip in progress is not in the history yet, so this is the car's window only roughly.
     */
    fun engineShare50(trips: List<TripConsumption>): Double? {
        val split = trips.asReversed().asSequence().mapNotNull { t ->
            val d = t.distanceKm?.takeIf { it > 0.0 }
            val h = t.hevKm
            if (d != null && h != null) d to h.coerceIn(0.0, d) else null
        }
        var km = 0.0
        var engine = 0.0
        for ((d, h) in split) {
            if (km >= RECENT_WINDOW_KM) break
            km += d
            engine += h
        }
        return if (km >= RECENT_MIN_KM) (engine / km).coerceIn(0.0, 1.0) else null
    }
}
