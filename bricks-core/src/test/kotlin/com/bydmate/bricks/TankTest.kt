package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TankTest {
    @Test fun litresAndToFull() {
        assertEquals(38.4, tankLitres(64, 60.0)!!, 1e-9)
        assertEquals(21.6, tankToFull(64, 60.0)!!, 1e-9)
    }
    @Test fun emptyAndFull() {
        assertEquals(0.0, tankLitres(0, 60.0)!!, 1e-9)
        assertEquals(60.0, tankToFull(0, 60.0)!!, 1e-9)
        assertEquals(0.0, tankToFull(100, 60.0)!!, 1e-9)
    }
    @Test fun outOfRangePercentIsClamped() {
        assertEquals(60.0, tankLitres(130, 60.0)!!, 1e-9)
        assertEquals(0.0, tankLitres(-5, 60.0)!!, 1e-9)
    }
    @Test fun unknownIsNull() {
        assertNull(tankLitres(null, 60.0)); assertNull(tankLitres(50, null)); assertNull(tankLitres(50, 0.0))
        assertNull(tankToFull(null, 60.0)); assertNull(tankToFull(50, null))
    }
    @Test fun curveOverridesLinear() {
        // Bottom-heavy: 0–50 % holds 36 of 60 L.
        val curve = TankCurve(60.0, List(10) { if (it < 5) 7.2 else 4.8 }, List(10) { 3 }, 0.0)
        assertEquals(36.0, tankLitres(50, 60.0, curve)!!, 1e-9)
        assertEquals(24.0, tankToFull(50, 60.0, curve)!!, 1e-9)
        assertEquals(36.0 + 0.5 * 4.8, tankLitres(55, 60.0, curve)!!, 1e-9)
        assertEquals(0.0, tankToFull(100, 60.0, curve)!!, 1e-9)
        assertEquals(60.0, tankToFull(0, 60.0, curve)!!, 1e-9)
        assertNull(tankLitres(null, 60.0, curve)); assertNull(tankToFull(50, null, curve)); assertNull(tankLitres(50, 0.0, curve))
    }
    @Test fun nullCurveKeepsOldResults() {
        assertEquals(38.4, tankLitres(64, 60.0, null)!!, 1e-9)
        assertEquals(21.6, tankToFull(64, 60.0, null)!!, 1e-9)
        assertEquals(60.0, tankLitres(130, 60.0, null)!!, 1e-9)
    }
    @Test fun needsTheTankSize() =
        assertEquals(setOf(ExtraNeed.RANGE), extraNeeds(setOf("phev.fuelLitres", "phev.fuelToFull")))
}
