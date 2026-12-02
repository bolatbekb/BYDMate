package com.bydmate.app.fork.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelTripBaselineTest {
    private val s1 = 1_000L
    private val s2 = 2_000L

    /** A trip whose counter first steps at km 1.0 (50.0 → 50.1): the baseline is (1.0 km, 50.1 L). */
    private fun started(b: FuelTripBaseline = FuelTripBaseline(), session: Long? = s1): FuelTripBaseline {
        assertNull(b.update(0.0, 50.0, session))
        assertNull(b.update(1.0, 50.1, session))
        return b
    }

    @Test fun litresPer100SinceTheFirstCounterStep() {
        val b = started()
        assertEquals(5.0, b.update(21.0, 51.1, s1)!!, 1e-9)
    }

    @Test fun shortTripIsNull() {
        val b = started()
        assertNull(b.update(3.0, 50.2, s1)) // 2 km since the baseline
    }

    @Test fun baselineWaitsForTheCounterToStep() {
        val b = FuelTripBaseline()
        assertNull(b.update(0.0, 50.0, s1))
        // the counter sits at 50.0 (mid-step): no baseline yet; ≥ 3 km without a step is under 0.1 L burnt
        assertEquals(0.0, b.update(10.0, 50.0, s1)!!, 1e-9)
        assertNull(b.update(12.0, 50.1, s1)) // first step: baseline (12 km, 50.1 L)
        assertNull(b.update(14.9, 50.2, s1)) // 2.9 km since the baseline
        assertEquals(1.0 / 20.0 * 100.0, b.update(32.0, 51.1, s1)!!, 1e-9)
    }

    @Test fun tripResetReBaselines() {
        val b = started()
        assertEquals(5.0, b.update(21.0, 51.1, s1)!!, 1e-9)
        // km drops back to ~0: a new trip, its baseline is the counter's next step
        assertNull(b.update(0.2, 52.0, s1))
        assertNull(b.update(1.2, 52.1, s1))
        assertEquals(5.0, b.update(11.2, 52.6, s1)!!, 1e-9)
    }

    @Test fun smallKmJitterIsNoReset() {
        val b = started()
        b.update(21.0, 51.1, s1)
        assertEquals(1.0 / 19.5 * 100.0, b.update(20.5, 51.1, s1)!!, 1e-9)
        assertEquals(1.5 / 30.0 * 100.0, b.update(31.0, 51.6, s1)!!, 1e-9)
    }

    @Test fun tripKmNullToValueReBaselines() {
        val b = started()
        assertNull(b.update(null, 51.0, null))
        assertNull(b.update(5.0, 51.0, s1))
        assertNull(b.update(6.0, 51.1, s1))
        assertEquals(4.0, b.update(16.0, 51.5, s1)!!, 1e-9)
    }

    @Test fun newSessionUnseenInBetweenReBaselines() {
        // trip 1 to 20 km; the home stops collecting; trip 2 runs to 25 km; the home sees 20 → 25 km
        val b = started()
        assertEquals(5.0, b.update(21.0, 51.1, s1)!!, 1e-9)
        assertNull(b.update(25.0, 53.0, s2))
        assertNull(b.update(26.0, 53.1, s2))
        assertEquals(5.0, b.update(36.0, 53.6, s2)!!, 1e-9)
    }

    @Test fun fuelNullIsNull() {
        val b = FuelTripBaseline()
        assertNull(b.update(0.0, null, s1))
        assertNull(b.update(20.0, null, s1))
        assertNull(b.update(21.0, 50.0, s1)) // first fuel seen: waits for the step
        assertNull(b.update(22.0, 50.1, s1)) // baseline (22 km, 50.1 L)
        assertEquals(5.0, b.update(42.0, 51.1, s1)!!, 1e-9)
        assertNull(b.update(50.0, null, s1))
    }

    @Test fun negativeDeltaIsNull() {
        val b = started()
        assertNull(b.update(21.0, 49.0, s1))
    }

    @Test fun evOnlyStretchIsZeroUntilTheCounterSteps() {
        val b = FuelTripBaseline()
        assertNull(b.update(0.0, 50.0, s1))
        assertNull(b.update(2.9, 50.0, s1)) // below 3 km: «—»
        assertEquals(0.0, b.update(3.0, 50.0, s1)!!, 1e-9)
        assertEquals(0.0, b.update(10.0, 50.0, s1)!!, 1e-9)
        // the engine starts: the first step is the baseline (10.5 km, 50.1 L), then the usual rule
        assertNull(b.update(10.5, 50.1, s1))
        assertNull(b.update(12.0, 50.2, s1))
        assertEquals(5.0, b.update(30.5, 51.1, s1)!!, 1e-9)
    }

    @Test fun zeroCountsKmFromWhenTheCounterWasFirstSeen() {
        val b = FuelTripBaseline()
        assertNull(b.update(0.0, null, s1))
        assertNull(b.update(10.0, 50.0, s1)) // the counter first seen at 10 km
        assertNull(b.update(12.0, 50.0, s1))
        assertEquals(0.0, b.update(13.0, 50.0, s1)!!, 1e-9)
    }
}
