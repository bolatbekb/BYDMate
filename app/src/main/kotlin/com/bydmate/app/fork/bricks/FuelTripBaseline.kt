package com.bydmate.app.fork.bricks

import com.bydmate.bricks.fuelPer100

/** A drop of the trip km by this much or more is a new trip, not odometer jitter. */
private const val RESET_DROP_KM = 1.0

/** The shortest stretch with a figure (as [fuelPer100]). */
private const val MIN_KM = 3.0

/**
 * fork (bricks): litres per 100 km of the trip under way, from the car's lifetime fuel counter
 * (`phev.fuelTotal`). A new trip starts on a new session ([update]'s `session`, so a trip that began while
 * nobody watched is still seen), on a trip km drop of ≥ 1 km, or when the trip km comes back after null.
 * The counter moves in 0.1 L steps, so the baseline (litres and km) is taken at its first step after the
 * start; the km count from there. Until that step, ≥ 3 km since the counter was first seen read 0.0. Null below 3 km from the baseline, without fuel, or when the counter fell.
 */
class FuelTripBaseline {
    private var lastKm: Double? = null
    private var lastSession: Long? = null
    private var seenL: Double? = null
    private var seenKm: Double? = null
    private var startKm: Double? = null
    private var startL: Double? = null

    @Synchronized
    fun update(tripKm: Double?, fuelTotalL: Double?, session: Long? = null): Double? {
        val prevKm = lastKm
        val prevSession = lastSession
        lastKm = tripKm
        lastSession = session
        val kmRestarted = tripKm == null || prevKm == null || tripKm <= prevKm - RESET_DROP_KM
        if (kmRestarted || session != prevSession) restart()
        if (tripKm == null || fuelTotalL == null) return null
        if (startL == null) watchCounter(tripKm, fuelTotalL)
        // ≥ 3 km since the counter was seen and still no step: under 0.1 L burnt, an electric stretch
        val sinceSeen = seenKm?.let { tripKm - it }
        return if (startL == null && sinceSeen != null && sinceSeen >= MIN_KM) {
            0.0
        } else {
            fuelPer100(startL, fuelTotalL, startKm?.let { tripKm - it })
        }
    }

    private fun restart() {
        seenL = null
        seenKm = null
        startKm = null
        startL = null
    }

    /** The first value seen, then the first step from it: the baseline. */
    private fun watchCounter(tripKm: Double, fuelTotalL: Double) {
        val seen = seenL
        if (seen == null) {
            seenL = fuelTotalL
            seenKm = tripKm
        } else if (fuelTotalL != seen) {
            startKm = tripKm
            startL = fuelTotalL
        }
    }
}
