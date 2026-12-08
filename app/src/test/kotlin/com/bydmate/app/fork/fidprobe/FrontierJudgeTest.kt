package com.bydmate.app.fork.fidprobe

import com.bydmate.app.data.nativestack.Decoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrontierJudgeTest {

    private val coolant = FidCandidate(
        device = 1006, fid = 843055176, range = -39..150, source = "test coolant",
    )

    @Test
    fun `valid coolant word passes with decoded value`() {
        val r = FrontierJudge.judge(coolant, 72)
        assertTrue(r is FrontierJudge.JudgeResult.Pass)
        assertEquals(72, (r as FrontierJudge.JudgeResult.Pass).decoded)
    }

    @Test
    fun `null word is rejected as no answer`() {
        val r = FrontierJudge.judge(coolant, null)
        assertEquals("no answer", (r as FrontierJudge.JudgeResult.Reject).reason)
    }

    @Test
    fun `link-error and wrong-direction and not-initialized words are sentinels`() {
        for (sentinel in listOf(0x0000FFFF, -10011, -10013, 0x000FFFFF)) {
            val r = FrontierJudge.judge(coolant, sentinel)
            assertEquals("word $sentinel", "sentinel", (r as FrontierJudge.JudgeResult.Reject).reason)
        }
    }

    @Test
    fun `in-range words that are not sentinels but out of envelope are rejected`() {
        // 255 (EV "absent" byte) and 200 are not SentinelDecoder sentinels but fall outside -39..150.
        for (word in listOf(255, 200, -40)) {
            val r = FrontierJudge.judge(coolant, word)
            assertEquals("word $word", "out of range", (r as FrontierJudge.JudgeResult.Reject).reason)
        }
    }

    @Test
    fun `temp with CAN offset decoder subtracts 40 before range check`() {
        val c = coolant.copy(decoder = Decoder.INT_TEMP_C_OFS40)
        val r = FrontierJudge.judge(c, 90) // 90 - 40 = 50
        assertEquals(50, (r as FrontierJudge.JudgeResult.Pass).decoded)
    }

    @Test
    fun `registry has a candidate for every frontier signal`() {
        for (id in FrontierSignal.entries) {
            assertTrue("spec for $id", FrontierRegistry.spec(id).candidates.isNotEmpty())
        }
    }

    private val aecElec = FidCandidate(device = 1007, fid = 1246777376, transact = 7, range = 3..80, source = "test aec")

    @Test
    fun `float AEC word in envelope passes with truncated value`() {
        val r = FrontierJudge.judge(aecElec, java.lang.Float.floatToRawIntBits(30.5f))
        assertEquals(30, (r as FrontierJudge.JudgeResult.Pass).decoded) // 30.5 -> toInt() = 30, in 3..80
    }

    @Test
    fun `float AEC word out of envelope is rejected`() {
        val r = FrontierJudge.judge(aecElec, java.lang.Float.floatToRawIntBits(120.0f))
        assertEquals("out of range", (r as FrontierJudge.JudgeResult.Reject).reason)
    }

    /**
     * Машина считает электро за 50 км на ВЕСЬ пробег, нетто: в HEV двигатель заряжает батарею и значение уходит
     * в минус (Leopard 5, 2026-12-08: −5,8). Живой fid не должен отбраковываться при подборе.
     */
    @Test
    fun `electric 50-km AEC of the registry accepts a negative net value`() {
        val spec = FrontierRegistry.specs.first { it.id == FrontierSignal.ELEC_AEC_50KM }
        for (c in spec.candidates) {
            val r = FrontierJudge.judge(c, java.lang.Float.floatToRawIntBits(-5.8f))
            assertEquals(-5, (r as FrontierJudge.JudgeResult.Pass).decoded)
        }
    }
}
