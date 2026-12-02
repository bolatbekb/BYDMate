package com.bydmate.app.fork.bricks

import com.bydmate.bricks.fuelPer100

/** A drop of the trip km by this much or more is a new trip, not odometer jitter. */
private const val RESET_DROP_KM = 1.0

/**
 * fork (bricks): litres per 100 km of the trip under way, from the car's lifetime fuel counter
 * (`phev.fuelTotal`). A new trip starts on a new session ([update]'s `session`, so a trip that began while
 * nobody watched is still seen), on a trip km drop of ≥ 1 km, or when the trip km comes back after null.
 * The counter moves in 0.1 L steps, so the baseline (litres and km) is taken at its first step after the
 * start; the km count from there. Null below 3 km from the baseline, without fuel, or when the counter fell.
 */
class FuelTripBaseline {
    private var lastKm: Double? = null
    private var lastSession: Long? = null
    private var seenL: Double? = null
    private var startKm: Double? = null
    private var startL: Double? = null

    @Synchronized
    fun update(tripKm: Double?, fuelTotalL: Double?, session: Long? = null): Double? {
        val prevKm = lastKm
        val prevSession = lastSession
        lastKm = tripKm
        lastSession = session
        val kmRestarted = tripKm == null || prevKm == null || tripKm <= prevKm - RESET_DROP_KM
        if (kmRestarted || session != prevSession) {
            seenL = null
            startKm = null
            startL = null
        }
        if (tripKm == null) return null
        if (startL == null && fuelTotalL != null) {
            val seen = seenL
            if (seen == null) {
                seenL = fuelTotalL
            } else if (fuelTotalL != seen) {
                startKm = tripKm
                startL = fuelTotalL
            }
        }
        return fuelPer100(startL, fuelTotalL, startKm?.let { tripKm - it })
    }
}
