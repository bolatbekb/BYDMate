package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RealRangeTest {
    private val seed = ConsumptionModel()
    private val trained = ConsumptionModel(kwhPerKm = 0.40, lPerKm = 0.12, evKmSeen = 800.0, iceKmSeen = 800.0)

    @Test fun noHistoryShowsCar() {
        val r = RealRangePredictor.compute(seed, 72, 64, 31.8, 60.0, 62, 1118, 18)
        assertEquals(62, r.evKm)
        assertEquals(1118, r.fuelKm)
        assertEquals(1180, r.totalKm)
    }

    @Test fun trainedMovesToHistory() {
        val r = RealRangePredictor.compute(trained, 72, 64, 31.8, 60.0, 62, 1118, 18)
        assertEquals(43, r.evKm)   // (0.72−0.18)*31.8/0.40 ≈ 42.9
        assertEquals(320, r.fuelKm) // 0.64*60/0.12
    }

    @Test fun emptyTankReleasesReserve() {
        val r = RealRangePredictor.compute(trained, 72, 2, 31.8, 60.0, 62, 1118, 18)
        assertEquals(57, r.evKm)   // effFloor 0: 0.72*31.8/0.40 ≈ 57.2
    }

    @Test fun economicalClampedToCar() {
        val r = RealRangePredictor.compute(trained.copy(kwhPerKm = 0.10), 72, 64, 31.8, 60.0, 20, 1118, 18)
        assertEquals(20, r.evKm)
    }

    @Test fun nullCapacityFallsBackToCar() {
        val r = RealRangePredictor.compute(trained, 72, 64, null, null, 62, 1118, 18)
        assertEquals(62, r.evKm)
        assertEquals(1118, r.fuelKm)
    }

    @Test fun allNull() {
        val r = RealRangePredictor.compute(trained, null, null, null, null, null, null, 18)
        assertNull(r.evKm)
        assertNull(r.fuelKm)
        assertNull(r.totalKm)
    }

    @Test fun kwhFromPercentValue() {
        assertEquals(23, kwhFromPercent(72, 31.8))
        assertNull(kwhFromPercent(null, 31.8))
        assertNull(kwhFromPercent(72, null))
        // SoH shrinks the usable pack: 72 % of 31.8 × 0.96 ≈ 21.98 → 22
        assertEquals(22, kwhFromPercent(72, 31.8, sohPct = 96.0))
    }

    @Test fun usableCapacityAppliesSoh() {
        assertEquals(31.8 * 0.96, usableCapacityKwh(31.8, 96.0)!!, 1e-9)
        // unknown or implausible SoH → the nominal capacity, untouched
        assertEquals(31.8, usableCapacityKwh(31.8, null)!!, 1e-9)
        assertEquals(31.8, usableCapacityKwh(31.8, 0.0)!!, 1e-9)
        assertEquals(31.8, usableCapacityKwh(31.8, 140.0)!!, 1e-9)
        assertNull(usableCapacityKwh(null, 96.0))
        assertNull(usableCapacityKwh(0.0, 96.0))
    }
}
