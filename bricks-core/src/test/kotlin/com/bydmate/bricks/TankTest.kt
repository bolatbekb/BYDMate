package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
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
    @Test fun staleCurveIgnored() {
        // Curve built for 60 L; the tank volume is now 50 L → linear on 50 L.
        val curve = TankCurve(60.0, List(10) { if (it < 5) 7.2 else 4.8 }, List(10) { 3 }, 0.0)
        assertEquals(25.0, tankLitres(50, 50.0, curve)!!, 1e-9)
        assertEquals(25.0, tankToFull(50, 50.0, curve)!!, 1e-9)
        // Within 0.01 L it still counts as the same tank.
        assertEquals(36.0, tankLitres(50, 60.005, curve)!!, 1e-9)
    }
    @Test fun nullCurveKeepsOldResults() {
        assertEquals(38.4, tankLitres(64, 60.0, null)!!, 1e-9)
        assertEquals(21.6, tankToFull(64, 60.0, null)!!, 1e-9)
        assertEquals(60.0, tankLitres(130, 60.0, null)!!, 1e-9)
    }
    @Test fun approxUnlessTheCurveIsConfidentThere() {
        // bins 0–40 % covered by 3 observations, the rest by fewer
        val curve = TankCurve(60.0, List(10) { 6.0 }, List(10) { if (it < 4) 3 else 2 }, 0.0)
        assertTrue(tankApprox(20, 60.0, null))
        assertFalse(tankApprox(20, 60.0, curve))
        assertTrue(tankApprox(55, 60.0, curve))
        // a stale curve (built for another volume) is the linear estimate: approximate everywhere
        assertTrue(tankApprox(20, 50.0, curve))
        assertTrue(tankApprox(20, null, curve))
        assertEquals("≈", tankApproxMark(20, 60.0, null))
        assertEquals("", tankApproxMark(20, 60.0, curve))
        assertEquals("≈", tankApproxMark(55, 60.0, curve))
    }
    @Test fun curveForTheTankOnly() {
        val curve = TankCurve(60.0, List(10) { 6.0 }, List(10) { 3 }, 0.0)
        assertSame(curve, tankCurveFor(curve, 60.0))
        assertSame(curve, tankCurveFor(curve, 60.005))
        assertNull(tankCurveFor(curve, 50.0))
        assertNull(tankCurveFor(curve, null))
        assertNull(tankCurveFor(null, 60.0))
    }
    @Test fun numIsExactByDefault() {
        assertFalse(MetricValue.Num(1.0).approx)
        assertTrue(MetricValue.Num(1.0, approx = true).approx)
    }
    @Test fun needsTheTankSize() =
        assertEquals(setOf(ExtraNeed.RANGE), extraNeeds(setOf("phev.fuelLitres", "phev.fuelToFull")))
    @Test fun fullTankHasNothingToFull() {
        // the day-one linear fit sums its bins: on 42, 47, 52 L that sum lands a few ULPs above the tank
        for (v in listOf(42.0, 47.0, 52.0)) {
            val linear = TankFit.fit(emptyList(), v)!!
            assertEquals(0.0, tankToFull(100, v, linear)!!, 0.0)
            assertEquals(v, tankLitres(100, v, linear)!!, 0.0)
            assertEquals(0.0, tankLitres(0, v, linear)!!, 0.0)
        }
    }
    @Test fun toFullNeverNegative() {
        var v = 30.0
        while (v <= 99.5) {
            val linear = TankFit.fit(emptyList(), v)!!
            for (p in 0..100) {
                assertTrue("to full at $p % of $v L", tankToFull(p, v, linear)!! >= 0.0)
                assertTrue("litres at $p % of $v L", tankLitres(p, v, linear)!! <= v)
            }
            v += 0.5
        }
    }
}
