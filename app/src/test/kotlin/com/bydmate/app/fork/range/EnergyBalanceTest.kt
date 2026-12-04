package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EnergyBalanceTest {
    private fun trip(km: Double?, l: Double?, socStart: Int?, socEnd: Int?, hev: Double? = 1.0) =
        TripConsumption(distanceKm = km, kwhConsumed = null, fuelLiters = l, hevKm = hev, socStart = socStart, socEnd = socEnd)

    /** 20 km, 3 L, battery +4 kWh (40 kWh, 50→60 %), kEv 0.30 → 20 + 13.33 km on fuel → 9.0 L/100. */
    @Test fun batteryGainedCountsAsFuelKm() {
        val r = EnergyBalance.estimate(listOf(trip(20.0, 3.0, 50, 60)), capacityKwh = 40.0, kEv = 0.30)
        assertEquals(0.090, r.lPerKm!!, 1e-9)
        assertEquals(33.333, r.kmFuel, 1e-3)
    }

    @Test fun batteryUnchangedIsLitresPerKm() {
        val r = EnergyBalance.estimate(listOf(trip(50.0, 4.0, 70, 70)), capacityKwh = 40.0, kEv = 0.30)
        assertEquals(0.08, r.lPerKm!!, 1e-9)
        assertEquals(50.0, r.kmFuel, 1e-9)
    }

    /** −6 kWh over 30 km with 1 L, kEv 0.3 → 30 − 20 = 10 km on fuel → 10 L/100. */
    @Test fun batteryDrainedTakesKmOff() {
        val r = EnergyBalance.estimate(listOf(trip(30.0, 1.0, 60, 45)), capacityKwh = 40.0, kEv = 0.30)
        assertEquals(10.0, r.kmFuel, 1e-9)
        assertEquals(0.10, r.lPerKm!!, 1e-9)
    }

    /** Parked engine heating (0 km, 0.4 L) is a real cost: (0.4 + 4) / 50 = 8.8 L/100. */
    @Test fun parkedHeatingCountsLitres() {
        val r = EnergyBalance.estimate(
            listOf(trip(0.0, 0.4, 70, 70, hev = 0.0), trip(50.0, 4.0, 70, 70)), capacityKwh = 40.0, kEv = 0.30,
        )
        assertEquals(0.088, r.lPerKm!!, 1e-9)
        assertEquals(50.0, r.kmFuel, 1e-9)
    }

    @Test fun unknownEvConsumptionIsUnknown() {
        val r = EnergyBalance.estimate(listOf(trip(20.0, 3.0, 50, 60)), capacityKwh = 40.0, kEv = null)
        assertNull(r.lPerKm)
        assertEquals(0.0, r.kmFuel, 0.0)
    }

    @Test fun unknownCapacityIsUnknown() {
        assertNull(EnergyBalance.estimate(listOf(trip(20.0, 3.0, 50, 60)), capacityKwh = null, kEv = 0.3).lPerKm)
    }

    @Test fun kmFuelNeverNegative() {
        // drained 10 kWh over 5 km with 0.2 L: 5 − 33 → 0 km
        assertEquals(0.0, EnergyBalance.kmFuel(trip(5.0, 0.2, 60, 35), 40.0, 0.3)!!, 0.0)
    }

    @Test fun tripsWithoutNewFormatOrSocSkipped() {
        val r = EnergyBalance.estimate(
            listOf(
                trip(50.0, 4.0, 70, 70),
                trip(100.0, 1.0, 70, 70, hev = null), // old format
                trip(100.0, 1.0, null, 70), // no soc
                trip(100.0, null, 70, 70), // no litres
                trip(null, 1.0, 70, 70), // no distance
            ),
            capacityKwh = 40.0, kEv = 0.3,
        )
        assertEquals(0.08, r.lPerKm!!, 1e-9)
    }

    /** Newest trips first, going back until ≥ 400 km on fuel: the old 5 L/100 trip falls out of the window. */
    @Test fun windowTakesMostRecent400Km() {
        val old = trip(300.0, 15.0, 70, 70) // 5 L/100
        val mid = trip(250.0, 25.0, 70, 70) // 10 L/100
        val recent = trip(200.0, 20.0, 70, 70) // 10 L/100
        val r = EnergyBalance.estimate(listOf(old, mid, recent), capacityKwh = 40.0, kEv = 0.3)
        assertEquals(0.10, r.lPerKm!!, 1e-9)
        assertEquals(450.0, r.kmFuel, 1e-9)
    }

    @Test fun implausibleResultIsNull() {
        assertNull(EnergyBalance.estimate(listOf(trip(10.0, 5.0, 70, 70)), 40.0, 0.3).lPerKm) // 50 L/100
        assertNull(EnergyBalance.estimate(listOf(trip(100.0, 0.0, 70, 70)), 40.0, 0.3).lPerKm) // pure EV only
    }

    @Test fun estimatorFillsVariantB() {
        val m = RangeEstimator.fromTrips(
            listOf(
                TripConsumption(100.0, 20.0, 0.0, 0.0, 80, 30), // EV: 0.20 kWh/km
                TripConsumption(20.0, null, 3.0, 15.0, 50, 60),
            ),
            capacityKwh = 40.0,
        )
        assertEquals(0.20, m.kwhPerKm!!, 1e-9)
        // EV trip: 100 − 20/0.2 = 0 km; engine trip: 20 + 4/0.2 = 40 km → 3 L / 40 km
        assertEquals(0.075, m.lPerKmB!!, 1e-9)
        assertEquals(40.0, m.iceKmSeenB, 1e-9)
        assertEquals(0.20, m.lPerKm!!, 1e-9) // A: 3 L over 15 engine km
    }

    /** Only trips that burned real fuel count: an EV-only trip (any battery noise) leaves B unchanged. */
    @Test fun evOnlyTripDoesNotChangeB() {
        val engine = trip(50.0, 4.0, 70, 70)
        val base = EnergyBalance.estimate(listOf(engine), 40.0, 0.3)
        val withEv = EnergyBalance.estimate(listOf(engine, trip(30.0, 0.0, 70, 69, hev = 0.0)), 40.0, 0.3)
        val withTrace = EnergyBalance.estimate(listOf(engine, trip(30.0, 0.04, 70, 69, hev = 0.0)), 40.0, 0.3)
        assertEquals(base, withEv)
        assertEquals(base, withTrace)
    }
}
