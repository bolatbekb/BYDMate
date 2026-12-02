package com.bydmate.app.fork.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelTripBaselineTest {
    @Test fun litresPer100SinceTripStart() {
        val b = FuelTripBaseline()
        assertNull(b.update(0.0, 50.0))
        assertEquals(5.0, b.update(20.0, 51.0)!!, 1e-9)
    }

    @Test fun shortTripIsNull() {
        val b = FuelTripBaseline()
        b.update(0.0, 50.0)
        assertNull(b.update(2.0, 50.1))
    }

    @Test fun tripResetReBaselines() {
        val b = FuelTripBaseline()
        b.update(0.0, 50.0)
        assertEquals(5.0, b.update(20.0, 51.0)!!, 1e-9)
        // a new trip: km drops back to ~0, the baseline is the fuel at the reset
        assertNull(b.update(0.2, 52.0))
        assertEquals(5.0, b.update(10.2, 52.5)!!, 1e-9)
    }

    @Test fun smallKmJitterIsNoReset() {
        val b = FuelTripBaseline()
        b.update(0.0, 50.0)
        b.update(20.0, 51.0)
        // a drop under 1 km (odometer jitter) keeps the trip
        assertEquals(1.0 / 19.5 * 100.0, b.update(19.5, 51.0)!!, 1e-9)
        assertEquals(1.5 / 30.0 * 100.0, b.update(30.0, 51.5)!!, 1e-9)
    }

    @Test fun tripKmNullToValueReBaselines() {
        val b = FuelTripBaseline()
        b.update(0.0, 50.0)
        assertNull(b.update(null, 51.0))
        assertNull(b.update(5.0, 51.0))
        assertEquals(4.0, b.update(15.0, 51.4)!!, 1e-9)
    }

    @Test fun fuelNullIsNull() {
        val b = FuelTripBaseline()
        assertNull(b.update(0.0, null))
        assertNull(b.update(20.0, null))
        // the first sample with fuel sets the baseline
        assertNull(b.update(21.0, 50.0))
        assertEquals(5.0, b.update(41.0, 51.0)!!, 1e-9)
        assertNull(b.update(50.0, null))
    }

    @Test fun negativeDeltaIsNull() {
        val b = FuelTripBaseline()
        b.update(0.0, 50.0)
        assertNull(b.update(20.0, 49.0))
    }
}
