package com.bydmate.app.fork.fidprobe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FrontierCacheTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun cache() = FrontierCache(File(tmp.newFolder(), FrontierCache.CACHE_FILE))

    private val sample: Map<FrontierSignal, Resolution>
        get() = linkedMapOf(
            FrontierSignal.COOLANT_C to Resolution.Accepted(
                FrontierRegistry.spec(FrontierSignal.COOLANT_C).candidates.first(), confirmed = true,
            ),
            FrontierSignal.MOTOR_T_FRONT to Resolution.Unsupported,
        )

    @Test
    fun `save then load keeps the accepted entries and drops the rest`() {
        val c = cache()
        c.save(sample, "FP", 100)
        // Only Accepted is persisted — an Unsupported/Pending "no" is never cached — so the Unsupported entry is gone.
        assertEquals(
            mapOf(FrontierSignal.COOLANT_C to sample.getValue(FrontierSignal.COOLANT_C)),
            c.load("FP", 100),
        )
    }

    @Test
    fun `different fingerprint invalidates the cache`() {
        val c = cache()
        c.save(sample, "FP", 100)
        assertNull(c.load("OTHER_FP", 100))
    }

    @Test
    fun `different app version invalidates the cache`() {
        val c = cache()
        c.save(sample, "FP", 100)
        assertNull(c.load("FP", 101))
    }

    @Test
    fun `missing file loads as null`() {
        assertNull(cache().load("FP", 100))
    }

    @Test
    fun `corrupt file loads as null without crashing`() {
        val file = File(tmp.newFolder(), FrontierCache.CACHE_FILE)
        file.writeText("not a valid header\nCOOLANT_C=garbage\n")
        assertNull(FrontierCache(file).load("FP", 100))
    }

    @Test
    fun `pending resolutions are not persisted`() {
        val c = cache()
        c.save(mapOf(FrontierSignal.COOLANT_C to Resolution.Pending), "FP", 100)
        val loaded = c.load("FP", 100)!!
        assertFalse(loaded.containsKey(FrontierSignal.COOLANT_C))
        assertTrue(loaded.isEmpty())
    }
}
