package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class TankCurveTest {
    private val tank = 60.0
    private val flat = tank / 10

    /** Litres between [a] and [b] % in a tank whose bins hold [bins] litres (truth for synthetic data). */
    private fun truth(bins: List<Double>, a: Int, b: Int): Double {
        val lo = minOf(a, b); val hi = maxOf(a, b)
        return (0 until 10).sumOf { i ->
            val over = (minOf(hi, i * 10 + 10) - maxOf(lo, i * 10)).coerceAtLeast(0)
            bins[i] * over / 10.0
        }
    }

    private fun fit(obs: List<TankObs>): TankCurve = TankFit.fit(obs, tank)!!

    @Test fun linearDataGivesLinear() {
        val bins = List(10) { flat }
        val obs = (0..90 step 5).flatMap { a -> listOf(10, 20).filter { a + it <= 100 }.map { d -> TankObs(a + d, a, truth(bins, a, a + d), 1.0) } }
        val c = fit(obs)
        c.binLitres.forEach { assertEquals(flat, it, 0.3) }
        assertEquals(0.0, c.rmsL, 0.3)
    }

    @Test fun bottomHeavyTankLearned() {
        // 0–50 % holds 60 % of the litres.
        val bins = List(10) { if (it < 5) 0.6 * tank / 5 else 0.4 * tank / 5 }
        val rnd = Random(42)
        val trips = List(30) {
            val d = 5 + rnd.nextInt(26)
            val from = d + rnd.nextInt(101 - d)
            TankObs(from, from - d, truth(bins, from, from - d), 1.0)
        }
        val refuels = listOf(10 to 90, 15 to 95, 5 to 100).map { (a, b) -> TankObs(a, b, truth(bins, a, b), 3.0) }
        val c = fit(trips + refuels)
        assertEquals(truth(bins, 0, 50), c.litresAt(50), 1.5)
        assertEquals(33, c.points)
    }

    @Test fun sparseStaysNearLinear() {
        listOf(
            listOf(TankObs(60, 40, 14.0, 1.0)),
            listOf(TankObs(60, 40, 14.0, 1.0), TankObs(45, 55, 7.5, 1.0)),
        ).forEach { obs ->
            val c = fit(obs)
            (0 until 10).filter { it !in 4..5 }.forEach { assertEquals("bin $it", flat, c.binLitres[it], 0.5) }
            assertEquals(tank, c.binLitres.sum(), 1e-9)
            assertEquals(tank, c.litresAt(100), 1e-9)
            assertEquals(c.binLitres.subList(0, 4).sum(), c.litresAt(40), 1e-9)
            assertTrue("the observation must move the fit", c.litresAt(60) - c.litresAt(40) > 12.0)
        }
    }

    @Test fun noisyStaysMonotonic() {
        val obs = listOf(
            TankObs(40, 60, 0.5, 1.0), TankObs(60, 40, 40.0, 1.0), TankObs(10, 20, 0.01, 3.0),
            TankObs(0, 100, 200.0, 1.0), TankObs(50, 55, 25.0, 1.0), TankObs(90, 100, 0.01, 3.0),
            TankObs(20, 30, 0.01, 3.0), TankObs(25, 35, 30.0, 1.0),
        )
        val c = fit(obs)
        c.binLitres.forEach { assertTrue("bin $it must be > 0", it > 0.0) }
        assertEquals(tank, c.binLitres.sum(), 1e-9)
        (1..100).forEach { assertTrue("litresAt($it) must grow", c.litresAt(it) > c.litresAt(it - 1)) }
        assertTrue(c.rmsL > 0.0)
    }

    @Test fun smallDeltaIgnored() {
        val base = listOf(TankObs(20, 50, 20.0, 1.0))
        val withSmall = base + TankObs(70, 74, 15.0, 3.0) + TankObs(4, 0, 10.0, 1.0)
        val a = fit(base); val b = fit(withSmall)
        (0 until 10).forEach { assertEquals(a.binLitres[it], b.binLitres[it], 1e-12) }
        assertEquals(a.binCount, b.binCount)
        assertEquals(1, b.points)
        val only = fit(listOf(TankObs(70, 74, 15.0, 3.0)))
        only.binLitres.forEach { assertEquals(flat, it, 1e-12) }
        assertEquals(0, only.points)
    }

    @Test fun sumsToTank() {
        val sets = listOf(
            emptyList(),
            listOf(TankObs(100, 0, 75.0, 3.0)),
            listOf(TankObs(80, 20, 20.0, 1.0), TankObs(30, 10, 30.0, 1.0)),
            listOf(TankObs(-10, 130, 60.0, 3.0), TankObs(95, 85, 2.0, 1.0)),
        )
        sets.forEach { obs ->
            val c = fit(obs)
            assertEquals(tank, c.binLitres.sum(), 1e-9)
            assertEquals(0.0, c.litresAt(0), 1e-9)
            assertEquals(tank, c.litresAt(100), 1e-9)
            assertEquals(tank, c.litresAt(150), 1e-9)
            assertEquals(0.0, c.litresAt(-3), 1e-9)
        }
        val empty = fit(emptyList())
        assertEquals(List(10) { 0 }, empty.binCount)
        assertEquals(0.0, empty.rmsL, 0.0)
        assertEquals(36.0, empty.litresAt(60), 1e-9)
    }

    @Test fun nonFiniteInputsAreIgnored() {
        assertNull(TankFit.fit(listOf(TankObs(10, 50, 20.0, 1.0)), Double.NaN))
        assertNull(TankFit.fit(emptyList(), Double.POSITIVE_INFINITY))
        val base = listOf(TankObs(20, 50, 20.0, 1.0))
        val a = fit(base)
        val bad = base + listOf(
            TankObs(60, 80, Double.NaN, 1.0), TankObs(60, 80, Double.POSITIVE_INFINITY, 1.0),
            TankObs(60, 80, 12.0, -3.0), TankObs(60, 80, 12.0, Double.NaN), TankObs(60, 80, 12.0, 0.0),
            TankObs(60, 80, -12.0, 1.0), TankObs(60, 80, 0.0, 1.0),
        )
        val b = fit(bad)
        (0 until 10).forEach { assertEquals(a.binLitres[it], b.binLitres[it], 1e-12) }
        assertEquals(1, b.points)
        b.binLitres.forEach { assertTrue(it.isFinite() && it > 0.0) }
        assertEquals(tank, b.binLitres.sum(), 1e-9)
        assertTrue(b.rmsL.isFinite())
    }

    @Test fun noTankIsNull() {
        assertNull(TankFit.fit(listOf(TankObs(10, 50, 20.0, 1.0)), 0.0))
        assertNull(TankFit.fit(emptyList(), -5.0))
    }

    @Test fun confidentNeedsThree() {
        val two = listOf(TankObs(40, 60, 12.0, 1.0), TankObs(45, 55, 6.0, 3.0))
        val c2 = fit(two)
        assertFalse(c2.confidentAt(45)); assertFalse(c2.confidentAt(10))
        assertEquals(2, c2.binCount[4]); assertEquals(0, c2.binCount[3])
        val c3 = fit(two + TankObs(52, 42, 6.0, 1.0))
        // 52→42 covers only 20 % of the 50–60 % bin: it counts toward 40–50 % alone
        assertTrue(c3.confidentAt(45)); assertFalse(c3.confidentAt(55)); assertFalse(c3.confidentAt(65))
        assertEquals(3, c3.binCount[4]); assertEquals(2, c3.binCount[5])
        assertFalse(c3.confidentAt(100)); assertFalse(c3.confidentAt(0))
        assertEquals(3, c3.points)
    }

    @Test fun wideRefuelsAreNotConfidence() {
        // historic refuels span most of the tank: they shape the fit but make no bin confident
        val wide = listOf(TankObs(15, 95, 52.0, 3.0), TankObs(20, 100, 50.0, 3.0), TankObs(25, 90, 42.0, 3.0))
        val c = fit(wide)
        (0..100).forEach { assertFalse("confident at $it %", c.confidentAt(it)) }
        assertEquals(List(10) { 0 }, c.binCount)
        assertEquals(3, c.points)
        // ... though the fit still uses them
        assertTrue(c.binLitres.any { kotlin.math.abs(it - flat) > 0.1 })
    }

    @Test fun narrowTripsAreConfidence() {
        val c = fit(List(3) { TankObs(50, 40, 6.0, 1.0) })
        assertTrue(c.confidentAt(45))
        assertEquals(3, c.binCount[4])
        assertFalse(c.confidentAt(35)); assertFalse(c.confidentAt(55))
    }

    @Test fun smallCoverOfABinDoesNotCount() {
        // 43→23 covers 30 % of the 40–50 % bin: it counts toward 20–30 % (70 %) and 30–40 %, not 40–50 %
        val c = fit(List(3) { TankObs(43, 23, 12.0, 1.0) })
        assertEquals(0, c.binCount[4])
        assertEquals(3, c.binCount[3])
        assertEquals(3, c.binCount[2])
        assertFalse(c.confidentAt(45))
    }

    @Test fun fractionalPercentInterpolatesInTheBin() {
        val c = TankCurve(60.0, List(10) { if (it < 5) 7.2 else 4.8 }, List(10) { 3 }, 0.0)
        assertEquals(36.0 + 0.25 * 4.8, c.litresAt(52.5), 1e-9)
        assertEquals(c.litresAt(50), c.litresAt(50.0), 1e-9)
        assertEquals(60.0, c.litresAt(100.0), 0.0)
        assertEquals(60.0, c.litresAt(130.0), 0.0)
        assertEquals(0.0, c.litresAt(-1.0), 0.0)
        assertEquals(0.0, c.litresAt(Double.NaN), 0.0)
    }
}
