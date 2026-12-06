package com.bydmate.app.fork.fidprobe

import com.bydmate.app.data.nativestack.FidProbe
import com.bydmate.app.data.nativestack.FidProbeRequest
import com.bydmate.app.data.nativestack.VehicleKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FrontierResolverManagerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private class CountingProbe(val answer: (Int, Int) -> Int?) : FidProbe {
        var calls = 0
        override suspend fun read(requests: List<FidProbeRequest>): List<Int?> {
            calls++
            return requests.map { answer(it.device, it.fid) }
        }
    }

    private val coolantCand = FrontierRegistry.spec(FrontierSignal.COOLANT_C).candidates.first()

    private fun allAccepted(): Map<FrontierSignal, Resolution> =
        FrontierSignal.entries.associateWith {
            Resolution.Accepted(FrontierRegistry.spec(it).candidates.first(), confirmed = false)
        }

    private fun cacheFile() = File(tmp.newFolder(), FrontierCache.CACHE_FILE)

    private fun manager(cacheFile: File, probe: FidProbe) = FrontierResolverManager(
        cache = FrontierCache(cacheFile),
        probe = probe,
        kindFlow = MutableStateFlow(VehicleKind.HYBRID),
        autoType = { 153 },
        fingerprint = "FP",
        version = 1,
        scope = CoroutineScope(Dispatchers.Unconfined),
        autoStart = false,
    )

    @Test
    fun `full cache hit installs without probing`() = runBlocking {
        val file = cacheFile()
        FrontierCache(file).save(allAccepted(), "FP", 1)
        val probe = CountingProbe { _, _ -> error("probe must not run when every signal is cached accepted") }
        val m = manager(file, probe)
        m.ensureResolved()
        assertTrue(m.resolution(FrontierSignal.COOLANT_C) is Resolution.Accepted)
        assertEquals(0, probe.calls)
    }

    @Test
    fun `cache miss probes and persists the accepted address`() = runBlocking {
        val file = cacheFile()
        val probe = CountingProbe { dev, fid -> if (dev == coolantCand.device && fid == coolantCand.fid) 72 else null }
        val m = manager(file, probe)
        m.ensureResolved()
        assertTrue(m.resolution(FrontierSignal.COOLANT_C) is Resolution.Accepted)
        assertTrue("probe ran", probe.calls > 0)
        assertNotNull("accepted result persisted", FrontierCache(file).load("FP", 1))
    }

    @Test
    fun `a never-answered signal stays pending, not cached as unsupported`() = runBlocking {
        val file = cacheFile()
        val probe = CountingProbe { _, _ -> null } // nothing answers at all → transport dead
        val m = manager(file, probe)
        m.ensureResolved()
        assertEquals(Resolution.Pending, m.resolution(FrontierSignal.COOLANT_C))
        assertNull("nothing persisted", FrontierCache(file).load("FP", 1))
    }

    @Test
    fun `reprobe probes fresh instead of trusting the cache seed`() = runBlocking {
        val file = cacheFile()
        FrontierCache(file).save(allAccepted(), "FP", 1)
        val probe = CountingProbe { dev, fid -> if (dev == coolantCand.device && fid == coolantCand.fid) 72 else null }
        val m = manager(file, probe)
        m.reprobe()
        assertTrue("reprobe forgot the cache and probed", probe.calls > 0)
        assertTrue(m.resolution(FrontierSignal.COOLANT_C) is Resolution.Accepted)
    }
}
