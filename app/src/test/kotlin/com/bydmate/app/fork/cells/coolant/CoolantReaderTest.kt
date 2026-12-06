package com.bydmate.app.fork.cells.coolant

import com.bydmate.app.data.vehicle.BatchReadItem
import com.bydmate.app.fork.fidprobe.FrontierRegistry
import com.bydmate.app.fork.fidprobe.FrontierSignal
import com.bydmate.app.fork.fidprobe.Resolution
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoolantReaderTest {

    private val candidate = FrontierRegistry.spec(FrontierSignal.COOLANT_C).candidates.first()
    private val accepted = Resolution.Accepted(candidate, confirmed = true)

    private fun reader(resolution: Resolution, reply: List<Pair<Int, Int>>?, onRead: () -> Unit = {}) =
        HelperCoolantReader(
            readBatch = { onRead(); reply },
            resolution = { resolution },
        )

    @Test
    fun `accepted and plausible value decodes`() = runBlocking {
        assertEquals(72, reader(accepted, listOf(0 to 72)).readC())
    }

    @Test
    fun `accepted but sentinel value is null`() = runBlocking {
        assertNull(reader(accepted, listOf(0 to 0x0000FFFF)).readC())
    }

    @Test
    fun `accepted but out-of-range value is null`() = runBlocking {
        assertNull(reader(accepted, listOf(0 to 255)).readC())
    }

    @Test
    fun `non-zero status is null`() = runBlocking {
        assertNull(reader(accepted, listOf(3 to 72)).readC())
    }

    @Test
    fun `unsupported does not touch the car`() = runBlocking {
        var read = false
        val r = reader(Resolution.Unsupported, listOf(0 to 72)) { read = true }
        assertNull(r.readC())
        assertTrue("helper must not be read when unsupported", !read)
    }

    @Test
    fun `pending does not touch the car`() = runBlocking {
        var read = false
        val r = reader(Resolution.Pending, listOf(0 to 72)) { read = true }
        assertNull(r.readC())
        assertTrue("helper must not be read when pending", !read)
    }

    @Test
    fun `dead transport is null`() = runBlocking {
        assertNull(reader(accepted, null).readC())
    }

    @Test
    fun `reads the resolved candidate address`() = runBlocking {
        var asked: BatchReadItem? = null
        HelperCoolantReader(
            readBatch = { asked = it.first(); listOf(0 to 80) },
            resolution = { accepted },
        ).readC()
        assertEquals(candidate.device, asked!!.dev)
        assertEquals(candidate.fid, asked!!.fid)
    }
}
