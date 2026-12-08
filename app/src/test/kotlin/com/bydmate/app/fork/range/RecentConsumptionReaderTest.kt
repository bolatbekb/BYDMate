package com.bydmate.app.fork.range

import com.bydmate.app.fork.fidprobe.FidCandidate
import com.bydmate.app.fork.fidprobe.Resolution
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecentConsumptionReaderTest {
    private fun bits(f: Float) = java.lang.Float.floatToRawIntBits(f)

    private fun accepted(fid: Int, range: IntRange) =
        Resolution.Accepted(FidCandidate(device = 1, fid = fid, transact = 7, range = range, source = "t"), confirmed = true)

    private fun reader(reply: Map<Int, Pair<Int, Int>>, elec: Resolution, fuel: Resolution) =
        HelperRecentConsumptionReader(
            readBatch = { items -> items.map { reply[it.fid] ?: (1 to 0) } }, // нет в карте → статус 1 (сбой)
            elec = { elec }, fuel = { fuel },
        )

    @Test fun readsBothFloatsInEnvelope() = runBlocking {
        val r = reader(
            mapOf(10 to (0 to bits(30.5f)), 20 to (0 to bits(9.0f))),
            elec = accepted(10, 3..80), fuel = accepted(20, 0..40),
        ).read()
        assertEquals(30.5, r.electricKwh100!!, 1e-4)
        assertEquals(9.0, r.fuelL100!!, 1e-4)
    }

    @Test fun outOfEnvelopeUnsupportedAndBadStatusAreNull() = runBlocking {
        val r = reader(
            mapOf(10 to (0 to bits(120.0f)), 20 to (3 to bits(9.0f))), // elec вне envelope; fuel статус != 0
            elec = accepted(10, 3..80), fuel = accepted(20, 0..40),
        ).read()
        assertNull(r.electricKwh100) // 120 > 80
        assertNull(r.fuelL100)       // статус 3
    }

    @Test fun unresolvedSignalIsNull() = runBlocking {
        val r = reader(emptyMap(), elec = Resolution.Unsupported, fuel = Resolution.Pending).read()
        assertNull(r.electricKwh100)
        assertNull(r.fuelL100)
    }

    /** Электро за 50 км у машины нетто: в HEV бывает минус (двигатель зарядил батарею) — это настоящее значение. */
    @Test fun negativeNetElectricIsRead() = runBlocking {
        val r = reader(mapOf(10 to (0 to bits(-5.8f))), elec = accepted(10, -60..80), fuel = Resolution.Unsupported).read()
        assertEquals(-5.8, r.electricKwh100!!, 1e-4)
    }
}
