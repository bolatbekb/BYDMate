package com.bydmate.app.fork.fidprobe

import com.bydmate.app.data.nativestack.FidProbe
import com.bydmate.app.data.nativestack.FidProbeRequest
import com.bydmate.app.data.nativestack.VehicleKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private val coolantFid = FrontierRegistry.spec(FrontierSignal.COOLANT_C).candidates.first().fid
    private val coolantDev = FrontierRegistry.spec(FrontierSignal.COOLANT_C).candidates.first().device

    private fun cacheFile() = File(tmp.newFolder(), FrontierCache.CACHE_FILE)

    private fun manager(cacheFile: File, probe: FidProbe) = FrontierResolverManager(
        cache = FrontierCache(cacheFile),
        probe = probe,
        kind = { VehicleKind.HYBRID },
        autoType = { 153 },
        fingerprint = "FP",
        version = 1,
        scope = CoroutineScope(Dispatchers.Unconfined),
        autoStart = false,
    )

    @Test
    fun `cache hit installs without probing`() = runBlocking {
        val file = cacheFile()
        FrontierCache(file).save(
            mapOf(
                FrontierSignal.COOLANT_C to Resolution.Accepted(
                    FrontierRegistry.spec(FrontierSignal.COOLANT_C).candidates.first(), confirmed = true,
                ),
            ),
            "FP", 1,
        )
        val probe = CountingProbe { _, _ -> error("probe must not run on a cache hit") }
        val m = manager(file, probe)
        m.ensureResolved()
        assertTrue(m.resolution(FrontierSignal.COOLANT_C) is Resolution.Accepted)
        assertEquals(0, probe.calls)
    }

    @Test
    fun `cache miss probes and persists`() = runBlocking {
        val file = cacheFile()
        val probe = CountingProbe { dev, fid -> if (dev == coolantDev && fid == coolantFid) 72 else null }
        val m = manager(file, probe)
        m.ensureResolved()
        assertTrue(m.resolution(FrontierSignal.COOLANT_C) is Resolution.Accepted)
        assertTrue("probe ran", probe.calls > 0)
        assertNotNull("result persisted", FrontierCache(file).load("FP", 1))
    }

    @Test
    fun `dead transport keeps pending and does not persist`() = runBlocking {
        val file = cacheFile()
        val probe = CountingProbe { _, _ -> null } // transport down
        val m = manager(file, probe)
        m.ensureResolved()
        assertEquals(Resolution.Pending, m.resolution(FrontierSignal.COOLANT_C))
        assertNull("nothing persisted", FrontierCache(file).load("FP", 1))
    }

    @Test
    fun `reprobe ignores cache`() = runBlocking {
        val file = cacheFile()
        FrontierCache(file).save(mapOf(FrontierSignal.COOLANT_C to Resolution.Unsupported), "FP", 1)
        val probe = CountingProbe { dev, fid -> if (dev == coolantDev && fid == coolantFid) 72 else null }
        val m = manager(file, probe)
        m.reprobe()
        assertTrue("reprobe overrode cached Unsupported", m.resolution(FrontierSignal.COOLANT_C) is Resolution.Accepted)
        assertFalse(probe.calls == 0)
    }
}
