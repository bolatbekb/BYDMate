package com.bydmate.app.fork.bricks

import com.bydmate.bricks.fuelPer100

/** A drop of the trip km by this much or more is a new trip, not odometer jitter. */
private const val RESET_DROP_KM = 1.0

/**
 * fork (bricks): litres per 100 km of the trip under way, from the car's lifetime fuel counter
 * (`phev.fuelTotal`). A new trip starts on a new session ([update]'s `session`, so a trip that began while
 * nobody watched is still seen), on a trip km drop of ≥ 1 km, or when the trip km comes back after null.
 * Litres and km are both counted from the first sample with a counter after the start (the anchor), so an
 * all-electric stretch reads 0.0; the counter's 0.1 L steps are an accepted error. Null below the core's
 * minimum km from the anchor ([fuelPer100]), without fuel, or when the counter fell.
 */
class FuelTripBaseline {
    private var lastKm: Double? = null
    private var lastSession: Long? = null
    private var seenL: Double? = null
    private var seenKm: Double? = null

    @Synchronized
    fun update(tripKm: Double?, fuelTotalL: Double?, session: Long? = null): Double? {
        val prevKm = lastKm
        val prevSession = lastSession
        lastKm = tripKm
        lastSession = session
        val kmRestarted = tripKm == null || prevKm == null || tripKm <= prevKm - RESET_DROP_KM
        if (kmRestarted || session != prevSession) {
            seenL = null
            seenKm = null
        }
        if (tripKm == null || fuelTotalL == null) return null
        if (seenL == null) {
            seenL = fuelTotalL
            seenKm = tripKm
        }
        return fuelPer100(seenL, fuelTotalL, seenKm?.let { tripKm - it })
    }
}
