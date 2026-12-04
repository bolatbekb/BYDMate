package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RangeVariantTest {
    private val raw = ConsumptionModel(
        kwhPerKm = 0.385, lPerKm = 0.144, evKmSeen = 900.0, iceKmSeen = 120.0, lPerKmB = 0.103, iceKmSeenB = 410.0,
    )

    @Test fun variantAKeepsTheEngineKmModel() {
        assertSame(raw, raw.forVariant(RangeVariant.A))
    }

    @Test fun variantBPutsTheBalanceIntoLPerKm() {
        val b = raw.forVariant(RangeVariant.B)
        assertEquals(0.103, b.lPerKm!!, 0.0)
        assertEquals(410.0, b.iceKmSeen, 0.0)
        assertEquals(0.385, b.kwhPerKm!!, 0.0)
        assertEquals(900.0, b.evKmSeen, 0.0)
    }

    @Test fun parseDefaultsToA() {
        assertEquals(RangeVariant.A, RangeVariant.parse(null))
        assertEquals(RangeVariant.A, RangeVariant.parse("x"))
        assertEquals(RangeVariant.B, RangeVariant.parse("B"))
    }

    /** The producer folds the trips once and hands consumers the chosen variant. */
    @Test fun producerSelectsVariant() {
        val trips = listOf(
            TripConsumption(100.0, 20.0, 0.0, 0.0, 80, 30),
            TripConsumption(20.0, null, 3.0, 15.0, 50, 60),
        )
        val a = RangeProducer.model(trips, 40.0, RangeVariant.A)
        val b = RangeProducer.model(trips, 40.0, RangeVariant.B)
        assertEquals(0.20, a.lPerKm!!, 1e-9)
        assertEquals(15.0, a.iceKmSeen, 1e-9)
        assertEquals(0.075, b.lPerKm!!, 1e-9)
        assertEquals(40.0, b.iceKmSeen, 1e-9)
    }
}
