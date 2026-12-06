package com.bydmate.app.fork.fidprobe

import com.bydmate.app.data.nativestack.FidProbe
import com.bydmate.app.data.nativestack.FidProbeRequest
import com.bydmate.app.data.nativestack.VehicleKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrontierResolverTest {

    /** A read per address: a single-element sequence repeats forever; a longer one is consumed per call. */
    private class ScriptProbe(private val script: Map<Pair<Int, Int>, List<Int?>>) : FidProbe {
        private val calls = HashMap<Pair<Int, Int>, Int>()
        override suspend fun read(requests: List<FidProbeRequest>): List<Int?> = requests.map { r ->
            val key = r.device to r.fid
            val seq = script[key] ?: return@map null
            if (seq.size == 1) seq[0] else seq.getOrNull(calls.getOrDefault(key, 0).also { calls[key] = it + 1 })
        }
    }

    private val resolver = FrontierResolver()

    @Test
    fun `coolant accepted and confirmed when hybrid fid answers plausibly`() = runBlocking {
        val probe = ScriptProbe(mapOf((1006 to 843055176) to listOf(72)))
        val out = resolver.resolve(VehicleKind.HYBRID, autoType = 153, probe = probe)
        val r = out.resolved[FrontierSignal.COOLANT_C]
        assertTrue(r is Resolution.Accepted)
        r as Resolution.Accepted
        assertEquals(843055176, r.candidate.fid)
        assertTrue("important signal must be confirmed", r.confirmed)
        assertFalse(out.transportDead)
    }

    @Test
    fun `coolant unsupported on EV because engine-coolant candidate requires hybrid`() = runBlocking {
        val probe = ScriptProbe(mapOf((1006 to 843055176) to listOf(72)))
        val out = resolver.resolve(VehicleKind.EV, autoType = null, probe = probe)
        assertEquals(Resolution.Unsupported, out.resolved[FrontierSignal.COOLANT_C])
    }

    @Test
    fun `coolant unsupported when the fid answers a sentinel`() = runBlocking {
        val probe = ScriptProbe(mapOf((1006 to 843055176) to listOf(0x0000FFFF)))
        val out = resolver.resolve(VehicleKind.HYBRID, autoType = null, probe = probe)
        assertEquals(Resolution.Unsupported, out.resolved[FrontierSignal.COOLANT_C])
    }

    @Test
    fun `second candidate wins when the first answers garbage out of range`() = runBlocking {
        // custom spec with two candidates: the first returns 182 (out of range), the second 55 (plausible).
        val spec = FrontierSignalSpec(
            id = FrontierSignal.MOTOR_T_FRONT, important = false,
            candidates = listOf(
                FidCandidate(9, 1, range = -39..150, source = "first"),
                FidCandidate(9, 2, range = -39..150, source = "second"),
            ),
        )
        val probe = ScriptProbe(mapOf((9 to 1) to listOf(182), (9 to 2) to listOf(55)))
        val out = FrontierResolver(listOf(spec)).resolve(VehicleKind.EV, autoType = null, probe = probe)
        val r = out.resolved[FrontierSignal.MOTOR_T_FRONT] as Resolution.Accepted
        assertEquals(2, r.candidate.fid)
        assertFalse("non-important signal is not confirmed", r.confirmed)
    }

    @Test
    fun `pinnedFor puts a model-confirmed candidate first`() = runBlocking {
        // Custom spec where the pinned candidate is listed SECOND; pinning must still probe it first.
        val spec = FrontierSignalSpec(
            id = FrontierSignal.COOLANT_C, important = false,
            candidates = listOf(
                FidCandidate(1, 100, range = -39..150, source = "generic"),
                FidCandidate(1, 200, range = -39..150, pinnedFor = setOf(153), source = "pinned L5"),
            ),
        )
        val probe = ScriptProbe(mapOf((1 to 100) to listOf(40), (1 to 200) to listOf(50)))
        val out = FrontierResolver(listOf(spec)).resolve(VehicleKind.EV, autoType = 153, probe = probe)
        val r = out.resolved[FrontierSignal.COOLANT_C] as Resolution.Accepted
        assertEquals(200, r.candidate.fid)
    }

    @Test
    fun `important signal is not accepted when a later confirmation read fails`() = runBlocking {
        // first read passes (72), second read is a sentinel -> confirmation fails -> no other candidate -> Unsupported.
        val probe = ScriptProbe(mapOf((1006 to 843055176) to listOf(72, 0x0000FFFF)))
        val out = resolver.resolve(VehicleKind.HYBRID, autoType = null, probe = probe, confirmRounds = 2)
        assertEquals(Resolution.Unsupported, out.resolved[FrontierSignal.COOLANT_C])
    }

    @Test
    fun `dead transport marks outcome and leaves never-answered signals pending`() = runBlocking {
        val probe = ScriptProbe(emptyMap()) // every read returns null → never answered
        val out = resolver.resolve(VehicleKind.HYBRID, autoType = null, probe = probe)
        assertTrue(out.transportDead)
        // never answered ≠ unsupported: stays Pending so a later pass can still find it (not cached as absent)
        assertEquals(Resolution.Pending, out.resolved[FrontierSignal.COOLANT_C])
    }

    @Test
    fun `a candidate that answers a sentinel is unsupported, one that never answers is pending`() = runBlocking {
        val answered = ScriptProbe(mapOf((1006 to 843055176) to listOf(0x0000FFFF))) // answered a sentinel
        assertEquals(
            Resolution.Unsupported,
            resolver.resolve(VehicleKind.HYBRID, autoType = null, probe = answered).resolved[FrontierSignal.COOLANT_C],
        )
        val silent = ScriptProbe(emptyMap()) // never answers
        assertEquals(
            Resolution.Pending,
            resolver.resolve(VehicleKind.HYBRID, autoType = null, probe = silent).resolved[FrontierSignal.COOLANT_C],
        )
    }

    @Test
    fun `only limits the probe to the requested signals`() = runBlocking {
        val probe = ScriptProbe(mapOf((1006 to 843055176) to listOf(72)))
        val out = resolver.resolve(
            VehicleKind.HYBRID, autoType = null, probe = probe, only = setOf(FrontierSignal.COOLANT_C),
        )
        assertTrue(out.resolved[FrontierSignal.COOLANT_C] is Resolution.Accepted)
        assertEquals(null, out.resolved[FrontierSignal.MOTOR_T_FRONT]) // not probed
    }
}
