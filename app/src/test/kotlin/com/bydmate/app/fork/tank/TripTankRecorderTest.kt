package com.bydmate.app.fork.tank

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.data.remote.diParsData
import com.bydmate.app.fork.ledger.data.LedgerDatabase
import com.bydmate.app.fork.ledger.data.TripTankDao
import com.bydmate.app.fork.ledger.data.TripTankEntity
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Tank % at both parked edges of a petrol trip, kept in the fork's ledger DB. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class TripTankRecorderTest {

    private lateinit var db: LedgerDatabase
    private lateinit var recorder: TripTankRecorder

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, LedgerDatabase::class.java).allowMainThreadQueries().build()
        recorder = TripTankRecorder(db.tripTankDao())
    }

    @After fun tearDown() = db.close()

    private fun tick(pct: Int?, fuel: Double?): DiParsData =
        diParsData(powerState = 2, mileage = 1000.0).copy(fuelPercent = pct, fuelTotalL = fuel)

    @Test fun recordsBothEdges() = runBlocking {
        recorder.onOpen(START, tick(pct = 64, fuel = 858.0))
        recorder.onClose(START, tick(pct = 51, fuel = 864.3))

        assertEquals(
            TripTankEntity(tripStartTs = START, pctStart = 64, pctEnd = 51, fuelTotalStart = 858.0, fuelTotalEnd = 864.3),
            db.tripTankDao().byTrip(START),
        )
        assertEquals(1, db.tripTankDao().all().first().size)
    }

    @Test fun evRecordsNothing() = runBlocking {
        recorder.onOpen(START, tick(pct = 255, fuel = null))
        recorder.onClose(START, tick(pct = 255, fuel = null))
        recorder.onOpen(START + 1, tick(pct = null, fuel = null))
        recorder.onClose(START + 1, tick(pct = null, fuel = null))
        recorder.onOpen(START + 2, tick(pct = -1, fuel = null))

        assertTrue(db.tripTankDao().all().first().isEmpty())
    }

    @Test fun closeWithoutOpenIgnored() = runBlocking {
        recorder.onClose(START, tick(pct = 51, fuel = 864.3))

        assertNull(db.tripTankDao().byTrip(START))
        assertTrue(db.tripTankDao().all().first().isEmpty())
    }

    @Test fun endEdgeWithoutTankPercentKeepsTheStart() = runBlocking {
        recorder.onOpen(START, tick(pct = 64, fuel = 858.0))
        recorder.onClose(START, tick(pct = 255, fuel = 864.3))

        val row = db.tripTankDao().byTrip(START)!!
        assertEquals(64, row.pctStart)
        assertNull(row.pctEnd)
        assertNull(row.fuelTotalEnd)
    }

    @Test fun recorderErrorDoesNotThrow() = runBlocking {
        val broken = mockk<TripTankDao> {
            coEvery { upsertStart(any(), any(), any()) } throws IllegalStateException("disk full")
            coEvery { setEnd(any(), any(), any()) } throws IllegalStateException("disk full")
        }
        val rec = TripTankRecorder(broken)

        rec.onOpen(START, tick(pct = 64, fuel = 858.0))
        rec.onClose(START, tick(pct = 51, fuel = 864.3))
        // reaching here is the assertion: TripRecorder never sees the failure
    }

    @Test fun cancellationStillPropagates() = runBlocking {
        val cancelled = mockk<TripTankDao> {
            coEvery { upsertStart(any(), any(), any()) } throws CancellationException("scope gone")
            coEvery { setEnd(any(), any(), any()) } throws CancellationException("scope gone")
        }
        val rec = TripTankRecorder(cancelled)

        assertThrows(CancellationException::class.java) { runBlocking { rec.onOpen(START, tick(pct = 64, fuel = 858.0)) } }
        assertThrows(CancellationException::class.java) { runBlocking { rec.onClose(START, tick(pct = 51, fuel = 864.3)) } }
        Unit
    }

    @Test fun zeroPercentEdgeIgnored() = runBlocking {
        // 0 % is the car's glitch (the refuel detector takes 1..100 only): no start edge, and no end edge either
        recorder.onOpen(START, tick(pct = 0, fuel = 858.0))
        assertNull(db.tripTankDao().byTrip(START))

        recorder.onOpen(START + 1, tick(pct = 64, fuel = 858.0))
        recorder.onClose(START + 1, tick(pct = 0, fuel = 859.2))
        val row = db.tripTankDao().byTrip(START + 1)!!
        assertEquals(64, row.pctStart)
        assertNull(row.pctEnd)
    }

    private companion object {
        const val START = 1_700_000_000_000L
    }
}
