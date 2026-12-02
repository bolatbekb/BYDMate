package com.bydmate.app.fork.bricks

import com.bydmate.bricks.fuelPer100

/** A drop of the trip km by this much or more is a new trip, not odometer jitter. */
private const val RESET_DROP_KM = 1.0

/**
 * fork (bricks): litres per 100 km of the trip under way, from the car's lifetime fuel counter
 * (`phev.fuelTotal`): its value when the trip was first seen is the baseline. A new trip (the trip km drops
 * by ≥ 1 km, or comes back after null) takes a new baseline; km count from the baseline, so a trip first
 * seen half-way is measured over the part seen. Null below 3 km, without fuel, or when the counter fell.
 */
class FuelTripBaseline {
    private var lastKm: Double? = null
    private var startKm: Double? = null
    private var startL: Double? = null

    @Synchronized
    fun update(tripKm: Double?, fuelTotalL: Double?): Double? {
        val prev = lastKm
        lastKm = tripKm
        if (tripKm == null || prev == null || tripKm <= prev - RESET_DROP_KM) {
            startKm = null
            startL = null
        }
        if (tripKm == null) return null
        if (startL == null && fuelTotalL != null) {
            startKm = tripKm
            startL = fuelTotalL
        }
        return fuelPer100(startL, fuelTotalL, startKm?.let { tripKm - it })
    }
}
