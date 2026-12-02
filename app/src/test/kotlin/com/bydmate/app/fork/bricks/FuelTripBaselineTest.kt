package com.bydmate.app.fork.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelTripBaselineTest {
    private val s1 = 1_000L
    private val s2 = 2_000L

    /** A trip first seen at (0.0 km, 50.0 L): that is the anchor. */
    private fun started(b: FuelTripBaseline = FuelTripBaseline(), session: Long? = s1): FuelTripBaseline {
        assertNull(b.update(0.0, 50.0, session))
        return b
    }

    @Test fun litresPer100SinceTheFirstSample() {
        val b = started()
        assertEquals(5.0, b.update(20.0, 51.0, s1)!!, 1e-9)
    }

    @Test fun shortTripIsNull() {
        val b = started()
        assertNull(b.update(2.9, 50.2, s1))
        assertEquals(0.2 / 3.0 * 100.0, b.update(3.0, 50.2, s1)!!, 1e-9)
    }

    @Test fun phevElectricStretchThenEngineCountsFromTheTripStart() {
        val b = started()
        assertNull(b.update(2.9, 50.0, s1)) // below 3 km: «—»
        assertEquals(0.0, b.update(3.0, 50.0, s1)!!, 1e-9) // all-electric so far
        assertEquals(0.0, b.update(10.5, 50.0, s1)!!, 1e-9)
        // the engine starts at 10.5 km: the figure keeps counting from the trip start
        assertEquals(0.1 / 12.0 * 100.0, b.update(12.0, 50.1, s1)!!, 1e-9)
        assertEquals(1.0 / 30.5 * 100.0, b.update(30.5, 51.0, s1)!!, 1e-9) // ≈ 3.28, not 5.0
    }

    @Test fun tripResetReAnchors() {
        val b = started()
        assertEquals(5.0, b.update(20.0, 51.0, s1)!!, 1e-9)
        // km drops back to ~0: a new trip anchored at its first sample
        assertNull(b.update(0.2, 52.0, s1))
        assertNull(b.update(3.1, 52.1, s1))
        assertEquals(5.0, b.update(10.2, 52.5, s1)!!, 1e-9)
    }

    @Test fun smallKmJitterIsNoReset() {
        val b = started()
        b.update(20.0, 51.0, s1)
        assertEquals(1.0 / 19.5 * 100.0, b.update(19.5, 51.0, s1)!!, 1e-9)
        assertEquals(1.5 / 30.0 * 100.0, b.update(30.0, 51.5, s1)!!, 1e-9)
    }

    @Test fun tripKmNullToValueReAnchors() {
        val b = started()
        assertNull(b.update(null, 51.0, null))
        assertNull(b.update(5.0, 51.0, s1)) // anchor (5 km, 51.0 L)
        assertEquals(4.0, b.update(15.0, 51.4, s1)!!, 1e-9)
    }

    @Test fun newSessionUnseenInBetweenReAnchors() {
        // trip 1 to 20 km; the home stops collecting; trip 2 runs to 25 km; the home sees 20 → 25 km
        val b = started()
        assertEquals(5.0, b.update(20.0, 51.0, s1)!!, 1e-9)
        assertNull(b.update(25.0, 53.0, s2)) // a new session: anchor (25 km, 53.0 L)
        assertNull(b.update(27.0, 53.1, s2))
        assertEquals(5.0, b.update(35.0, 53.5, s2)!!, 1e-9)
    }

    @Test fun counterFirstSeenMidTripAnchorsThere() {
        val b = FuelTripBaseline()
        assertNull(b.update(0.0, null, s1))
        assertNull(b.update(20.0, null, s1))
        assertNull(b.update(21.0, 50.0, s1)) // the counter first seen at 21 km: anchor
        assertNull(b.update(23.9, 50.1, s1))
        assertEquals(0.0, b.update(24.0, 50.0, s1)!!, 1e-9)
        assertEquals(5.0, b.update(41.0, 51.0, s1)!!, 1e-9)
    }

    @Test fun fuelNullIsNull() {
        val b = started()
        assertNull(b.update(20.0, null, s1))
        // the anchor holds through a null sample
        assertEquals(5.0, b.update(20.0, 51.0, s1)!!, 1e-9)
    }

    @Test fun negativeDeltaIsNull() {
        val b = started()
        assertNull(b.update(20.0, 49.0, s1))
    }
}
