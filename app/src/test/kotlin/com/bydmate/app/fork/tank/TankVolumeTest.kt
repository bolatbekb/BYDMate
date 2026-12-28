package com.bydmate.app.fork.tank

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bydmate.app.fork.ledger.data.LedgerDatabase
import com.bydmate.app.fork.ledger.data.LedgerRepository
import com.bydmate.app.fork.ledger.data.LedgerSettingEntity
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

/** One tank field: the author's setting; the volume an older build kept in the ledger moves there once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class TankVolumeTest {
    private lateinit var db: LedgerDatabase
    private val author = MemoryTankVolumeStore()

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    private suspend fun legacy(v: String?) =
        db.settingDao().set(LedgerSettingEntity(LedgerRepository.KEY_TANK_CAPACITY, v))

    @Test fun `the old ledger volume moves into an empty author field and leaves the ledger`() = runBlocking {
        legacy("83.0")
        val repo = LedgerRepository(db, TankVolume(author, db))
        assertEquals(83.0, repo.tankCapacityL()!!, 0.0)
        assertEquals("83", author.value.value)
        assertNull(db.settingDao().get(LedgerRepository.KEY_TANK_CAPACITY))
    }

    @Test fun `a volume already in the author field wins over the old ledger one`() = runBlocking {
        author.value.value = "60"
        legacy("83.0")
        assertEquals(60.0, TankVolume(author, db).liters()!!, 0.0)
        assertEquals("60", author.value.value)
        assertNull(db.settingDao().get(LedgerRepository.KEY_TANK_CAPACITY))
    }

    @Test fun `saving writes the author field, clearing empties it`() = runBlocking {
        val repo = LedgerRepository(db, TankVolume(author, db))
        repo.setTankCapacityL(52.5)
        assertEquals("52.5", author.value.value)
        assertEquals(52.5, repo.tankCapacityL()!!, 0.0)
        repo.setTankCapacityL(null)
        assertEquals("", author.value.value)
        assertNull(repo.tankCapacityL())
    }

    @Test fun `a volume typed in the author settings is seen by the fork, also live`() = runBlocking {
        val tank = TankVolume(author, db)
        author.value.value = "70,5"
        assertEquals(70.5, tank.liters()!!, 0.0)
        author.value.value = "45"
        assertEquals(45.0, withTimeout(5_000L) { tank.observe().first { it == 45.0 } }!!, 0.0)
    }

    @Test fun `the first observed value already has the moved volume`() = runBlocking {
        legacy("83")
        assertEquals(83.0, withTimeout(5_000L) { TankVolume(author, db).observe().first() }!!, 0.0)
    }

    @Test fun `garbage reads as no volume`() {
        assertNull(TankVolume.parse(""))
        assertNull(TankVolume.parse("abc"))
        assertNull(TankVolume.parse("-5"))
        assertEquals("83", TankVolume.format(83.0))
        assertEquals("83.5", TankVolume.format(83.5))
    }
}
