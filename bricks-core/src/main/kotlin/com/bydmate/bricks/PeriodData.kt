@file:Suppress("MatchingDeclarationName") // TripLite is the data class of a file of trip-period functions

package com.bydmate.bricks

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class TripLite(val startMs: Long, val km: Double?, val kwh: Double?, val liters: Double?, val cost: Double?)

/** kWh/100 km per local day (trips without kWh are ignored), 7 days ending today, oldest first; null for days without a usable distance. */
fun weekPer100(trips: List<TripLite>, today: LocalDate, zone: ZoneId): List<Double?> {
    val km = DoubleArray(7)
    val kwh = DoubleArray(7)
    // no kWh: the trip is skipped entirely, nothing is invented
    val usable = trips.filter { it.kwh != null && (it.km ?: 0.0) > 0.5 }
    for (t in usable) {
        val day = Instant.ofEpochMilli(t.startMs).atZone(zone).toLocalDate()
        val idx = 6 - ChronoUnit.DAYS.between(day, today).toInt()
        if (idx in 0..6) {
            km[idx] += t.km ?: 0.0
            kwh[idx] += t.kwh ?: 0.0
        }
    }
    return List(7) { if (km[it] > 0.5) kwh[it] / km[it] * 100.0 else null }
}

/** Trips with km > 0.05, newest first. */
fun periodEvents(trips: List<TripLite>, limit: Int): List<TripLite> =
    trips.filter { (it.km ?: 0.0) > 0.05 }.sortedByDescending { it.startMs }.take(limit)
