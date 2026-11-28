package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RangeEstimatorTest {
    @Test fun empty() {
        val m = RangeEstimator.fromTrips(emptyList())
        assertNull(m.kwhPerKm)
        assertNull(m.lPerKm)
        assertEquals(0.0, m.evKmSeen, 0.0)
        assertEquals(0.0, m.iceKmSeen, 0.0)
    }

    @Test fun evTripsBuildKwhPerKm() {
        val m = RangeEstimator.fromTrips(
            listOf(
                TripConsumption(100.0, 18.0, null, 0.0),
                TripConsumption(100.0, 20.0, null, 0.0),
            ),
        )
        assertNotNull(m.kwhPerKm)
        assertTrue(m.kwhPerKm!! in 0.18..0.20)
        assertNull(m.lPerKm)
        assertEquals(200.0, m.evKmSeen, 0.0)
    }

    @Test fun iceTripsBuildLPerKm() {
        val m = RangeEstimator.fromTrips(listOf(TripConsumption(120.0, null, 8.0, 100.0)))
        assertNotNull(m.lPerKm)
        assertTrue(m.lPerKm!! in 0.079..0.081)
        assertEquals(100.0, m.iceKmSeen, 0.0)
        assertNull(m.kwhPerKm)
    }

    @Test fun outlierRejected() {
        val m = RangeEstimator.fromTrips(listOf(TripConsumption(10.0, 500.0, null, 0.0)))
        assertNull(m.kwhPerKm)
        assertEquals(0.0, m.evKmSeen, 0.0)
    }

    @Test fun oldFormatNullHevIgnored() {
        val m = RangeEstimator.fromTrips(listOf(TripConsumption(50.0, 10.0, 4.0, null)))
        assertNull(m.kwhPerKm)
        assertNull(m.lPerKm)
    }

    @Test fun longerTripPullsMore() {
        val m = RangeEstimator.fromTrips(
            listOf(
                TripConsumption(5.0, 1.5, null, 0.0),
                TripConsumption(300.0, 45.0, null, 0.0),
            ),
        )
        assertTrue(m.kwhPerKm!! < 0.20)
    }

    /** Order matters: the most recent (last-folded) trip weighs most. The VM must fold oldest→newest. */
    @Test fun recentTripWeighsMore() {
        val recentLow = RangeEstimator.fromTrips(
            listOf(TripConsumption(50.0, 15.0, null, 0.0), TripConsumption(400.0, 60.0, null, 0.0)), // older 0.30, recent 0.15
        )
        val recentHigh = RangeEstimator.fromTrips(
            listOf(TripConsumption(50.0, 7.5, null, 0.0), TripConsumption(400.0, 120.0, null, 0.0)), // older 0.15, recent 0.30
        )
        assertTrue(recentLow.kwhPerKm!! < recentHigh.kwhPerKm!!)
    }
}
