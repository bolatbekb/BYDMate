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

    @Test fun energyFromSocValue() {
        assertEquals(23, energyFromSocKwh(72, 31.8))
        assertNull(energyFromSocKwh(null, 31.8))
        assertNull(energyFromSocKwh(72, null))
        // SoH shrinks the usable pack: 72 % of 31.8 × 0.96 ≈ 21.98 → 22
        assertEquals(22, energyFromSocKwh(72, 31.8, sohPct = 96.0))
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

    @Test fun packEnergyPrefersBmsElseChargeTimesCapacity() {
        assertEquals(18.8, packEnergyKwh(18.8, 59, 31.8)!!, 1e-9)
        assertEquals(31.8 * 0.59, packEnergyKwh(null, 59, 31.8)!!, 1e-9)
        assertEquals(31.8 * 0.59, packEnergyKwh(0.0, 59, 31.8)!!, 1e-9)
        assertEquals(31.8, packEnergyKwh(40.0, 59, 31.8)!!, 1e-9) // BMS figure capped at nominal
        assertNull(packEnergyKwh(null, 59, null))
        assertNull(packEnergyKwh(null, null, 31.8))
    }

    @Test fun packEnergySohShrinksDerivedNotBms() {
        // derived: 59 % of the worn pack (31.8 × 0.96)
        assertEquals(31.8 * 0.96 * 0.59, packEnergyKwh(0.0, 59, 31.8, sohPct = 96.0)!!, 1e-9)
        // a live BMS figure is real energy already — SoH is not applied on top of it
        assertEquals(18.8, packEnergyKwh(18.8, 59, 31.8, sohPct = 96.0)!!, 1e-9)
    }

    @Test fun energyToFullNeverBelowZeroAndSohAware() {
        assertEquals(13.0, energyToFullKwh(18.8, 31.8)!!, 1e-9)
        assertEquals(0.0, energyToFullKwh(33.0, 31.8)!!, 1e-9)
        assertNull(energyToFullKwh(null, 31.8))
        // worn usable = 31.8 × 0.90 = 28.62; to full from 18.8 = 28.62 − 18.8
        assertEquals(31.8 * 0.90 - 18.8, energyToFullKwh(18.8, 31.8, sohPct = 90.0)!!, 1e-9)
        // a full worn battery (held == usable) → 0, never cap × (1 − SoH)
        assertEquals(0.0, energyToFullKwh(31.8 * 0.90, 31.8, sohPct = 90.0)!!, 1e-9)
    }

    @Test fun chargeEtaSohAware() {
        assertEquals(53, chargeMinutesToFull(true, 78, 30.0, -7.5))
        assertNull(chargeMinutesToFull(false, 78, 30.0, 7.5))
        assertNull(chargeMinutesToFull(true, 100, 30.0, 7.5))
        assertNull(chargeMinutesToFull(true, 78, 30.0, 0.3))
        assertNull(chargeMinutesToFull(true, 78, null, 7.5))
        // worn pack 30 × 0.90 = 27 usable → ceil(0.22 × 27 / 7.5 × 60) = 48, below the 53 at full health
        assertEquals(48, chargeMinutesToFull(true, 78, 30.0, -7.5, sohPct = 90.0))
    }
}
