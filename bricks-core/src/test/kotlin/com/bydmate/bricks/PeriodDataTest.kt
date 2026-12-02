package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PeriodDataTest {
    private val z = java.time.ZoneId.of("UTC")
    private val d = java.time.LocalDate.of(2026, 12, 2)
    private fun at(day: Int, month: Int = 12, h: Int = 10) =
        java.time.ZonedDateTime.of(2026, month, day, h, 0, 0, 0, z).toInstant().toEpochMilli()

    @Test fun weekBuckets() {
        val w = weekPer100(listOf(TripLite(at(2), 10.0, 2.0, null, null), TripLite(at(26, 11), 20.0, 3.0, null, null),
            TripLite(at(25, 11), 50.0, 9.0, null, null), TripLite(at(30, 11), 0.3, 0.1, null, null)), d, z)
        assertEquals(7, w.size); assertEquals(20.0, w[6]!!, 1e-9); assertEquals(15.0, w[0]!!, 1e-9); assertNull(w[4])
    }

    @Test fun eventsNewestFirst() = assertEquals(listOf(at(2), at(1)),
        periodEvents(listOf(TripLite(at(1), 5.0, null, null, null), TripLite(at(2), 1.0, null, null, null), TripLite(at(2, h = 11), 0.01, null, null, null)), 5).map { it.startMs })

    @Test fun nullKwhTripsAreSkipped() {
        val onlyNull = weekPer100(listOf(TripLite(at(2), 10.0, null, null, null)), d, z)
        assertNull(onlyNull[6])
        val mixed = weekPer100(listOf(TripLite(at(2), 10.0, 2.0, null, null), TripLite(at(2, h = 12), 90.0, null, null, null)), d, z)
        assertEquals(20.0, mixed[6]!!, 1e-9)
    }

    @Test fun halfKilometreBoundary() {
        assertNull(weekPer100(listOf(TripLite(at(2), 0.5, 1.0, null, null)), d, z)[6])
        assertEquals(200.0, weekPer100(listOf(TripLite(at(2), 0.6, 1.2, null, null)), d, z)[6]!!, 1e-9)
    }

    @Test fun eventsLimit() = assertEquals(listOf(at(3), at(2)),
        periodEvents(listOf(TripLite(at(1), 5.0, null, null, null), TripLite(at(3), 5.0, null, null, null), TripLite(at(2), 5.0, null, null, null)), 2).map { it.startMs })

    @Test fun litresPer100OfFuelTrips() {
        val now = at(2, h = 12)
        val trips = listOf(
            TripLite(at(1), 40.0, 3.0, 2.0, null), // 2 l over 40 km
            TripLite(at(30, 11), 20.0, 2.0, 1.0, null), // 1 l over 20 km
            TripLite(at(29, 11), 50.0, 8.0, null, null), // no fuel: not counted
            TripLite(at(30, 11), null, null, 3.0, null), // no km: not counted
            TripLite(at(24, 11), 10.0, null, 5.0, null), // older than 7 days
        )
        assertEquals(5.0, litresPer100(trips, now)!!, 1e-9)
        assertNull(litresPer100(listOf(TripLite(at(1), 40.0, 3.0, null, null)), now))
        assertNull(litresPer100(emptyList(), now))
    }
}
