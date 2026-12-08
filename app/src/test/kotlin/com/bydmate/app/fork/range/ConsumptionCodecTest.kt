package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Test

class ConsumptionCodecTest {
    @Test fun roundTrip() {
        val m = ConsumptionModel(0.4, 0.12, 800.0, 150.0)
        assertEquals(m, ConsumptionCodec.decode(ConsumptionCodec.encode(m)))
    }

    @Test fun nullsRoundTrip() {
        val m = ConsumptionModel()
        assertEquals(m, ConsumptionCodec.decode(ConsumptionCodec.encode(m)))
    }

    @Test fun decodeNull() {
        assertEquals(ConsumptionModel(), ConsumptionCodec.decode(null))
    }

    @Test fun decodeGarbage() {
        assertEquals(ConsumptionModel(), ConsumptionCodec.decode("не;число;x"))
    }

    @Test fun roundTripWithVariantB() {
        val m = ConsumptionModel(0.4, 0.12, 800.0, 150.0, lPerKmB = 0.09, iceKmSeenB = 420.0)
        assertEquals(m, ConsumptionCodec.decode(ConsumptionCodec.encode(m)))
    }

    /** A model stored by the previous version (four fields) still reads, with Variant B unknown. */
    @Test fun oldFourFieldStringDecodes() {
        assertEquals(ConsumptionModel(0.4, 0.12, 800.0, 150.0), ConsumptionCodec.decode("0.4;0.12;800.0;150.0"))
    }

    @Test fun roundTripWithEngineShare() {
        val m = ConsumptionModel(kwhPerKm = 0.359, lPerKm = 0.156, evKmSeen = 628.0, iceKmSeen = 223.0, engineShare50 = 0.919)
        assertEquals(m, ConsumptionCodec.decode(ConsumptionCodec.encode(m)))
    }

    @Test fun olderStringReadsTheShareAsUnknown() {
        assertEquals(null, ConsumptionCodec.decode("0.2;0.1;10.0;20.0;0.08;30.0").engineShare50)
    }
}
