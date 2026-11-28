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
}
