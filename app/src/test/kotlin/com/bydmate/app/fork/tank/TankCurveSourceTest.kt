package com.bydmate.app.fork.tank

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bydmate.app.fork.ledger.data.LedgerDatabase
import com.bydmate.app.fork.ledger.data.LedgerRepository
import com.bydmate.bricks.TankCurve
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicLong

/** The app's one tank curve: refit on any input change, reset by «Сбросить» or a new tank volume. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class TankCurveSourceTest {
    private lateinit var db: LedgerDatabase
    private lateinit var repo: LedgerRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val now = AtomicLong(10_000L)
    private lateinit var store: TankCurveStore
    private lateinit var source: TankCurveSource

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, LedgerDatabase::class.java).build()
        val tank = TankVolume(MemoryTankVolumeStore(), db)
        repo = LedgerRepository(db, tank)
        store = TankCurveStore(db, tank)
        source = TankCurveSource(repo, store, db.tripTankDao(), scope, now::get, settleMs = 300L)
    }

    @After fun tearDown() {
        scope.cancel()
        db.close()
    }

    private suspend fun awaitCurve(ok: (TankCurve?) -> Boolean): TankCurve? =
        withTimeout(5_000L) { source.curve.first(ok) }

    private suspend fun addTrip(ts: Long, from: Int, to: Int, fuelFrom: Double, fuelTo: Double) {
        db.tripTankDao().upsertStart(ts, from, fuelFrom)
        db.tripTankDao().setEnd(ts, to, fuelTo)
    }

    @Test fun noVolumeNoCurve() = runBlocking {
        addTrip(1_000L, 64, 51, 858.0, 864.3)
        assertNull(awaitCurve { it == null })
    }

    @Test fun refitsOnNewTrip() = runBlocking {
        repo.setTankCapacityL(60.0)
        assertEquals(0, awaitCurve { it != null }!!.points)
        addTrip(1_000L, 64, 51, 858.0, 864.3)
        assertEquals(60.0, awaitCurve { it?.points == 1 }!!.tankL, 0.0)
    }

    @Test fun resetStoresTimeAndDropsOlder() = runBlocking {
        repo.setTankCapacityL(60.0)
        addTrip(1_000L, 64, 51, 858.0, 864.3)
        awaitCurve { it?.points == 1 }
        source.reset()
        assertEquals(10_000L, store.resetMs())
        awaitCurve { it?.points == 0 }
        addTrip(20_000L, 51, 40, 864.3, 869.0)
        awaitCurve { it?.points == 1 }
        Unit
    }

    @Test fun firstVolumeKeepsData() = runBlocking {
        addTrip(1_000L, 64, 51, 858.0, 864.3)
        repo.setTankCapacityL(60.0)
        awaitCurve { it?.points == 1 }
        withTimeout(5_000L) { while (store.volumeL() != 60.0) kotlinx.coroutines.delay(10L) }
        assertEquals(0L, store.resetMs())
    }

    @Test fun volumeChangeResets() = runBlocking {
        repo.setTankCapacityL(60.0)
        addTrip(1_000L, 64, 51, 858.0, 864.3)
        awaitCurve { it?.points == 1 }
        withTimeout(5_000L) { while (store.volumeL() != 60.0) kotlinx.coroutines.delay(10L) }
        repo.setTankCapacityL(50.0)
        val c = awaitCurve { it?.tankL == 50.0 }!!
        assertEquals(0, c.points)
        assertEquals(10_000L, store.resetMs())
    }

    @Test fun typingThroughAVolumeDoesNotReset() = runBlocking {
        repo.setTankCapacityL(60.0)
        addTrip(1_000L, 64, 51, 858.0, 864.3)
        awaitCurve { it?.points == 1 }
        withTimeout(5_000L) { while (store.volumeL() != 60.0) kotlinx.coroutines.delay(10L) }
        // «Мой автомобиль» saves on every keystroke: 60 → 6 → 60 settles back to the same volume
        repo.setTankCapacityL(6.0)
        repo.setTankCapacityL(60.0)
        kotlinx.coroutines.delay(1_000L)
        assertEquals(0L, store.resetMs())
        assertEquals(1, awaitCurve { it != null }!!.points)
    }
}
