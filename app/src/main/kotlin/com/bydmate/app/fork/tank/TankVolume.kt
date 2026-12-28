package com.bydmate.app.fork.tank

import com.bydmate.app.data.repository.SettingsRepository
import com.bydmate.app.fork.ledger.data.LedgerDatabase
import com.bydmate.app.fork.ledger.data.LedgerRepository
import com.bydmate.app.fork.ledger.data.LedgerSettingEntity
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** The raw text of the tank volume setting ("" = not set). */
interface TankVolumeStore {
    suspend fun read(): String
    suspend fun write(raw: String)
    fun observe(): Flow<String>
}

/** The author's «fuel tank» setting: one field for both apps, so switching back to the original keeps it. */
class AuthorTankVolumeStore @Inject constructor(private val settings: SettingsRepository) : TankVolumeStore {
    override suspend fun read(): String = settings.getString(SettingsRepository.KEY_FUEL_TANK_LITERS, "")
    override suspend fun write(raw: String) = settings.setString(SettingsRepository.KEY_FUEL_TANK_LITERS, raw)
    override fun observe(): Flow<String> = settings.observeString(SettingsRepository.KEY_FUEL_TANK_LITERS).map { it.orEmpty() }
}

/** In memory, for tests. */
class MemoryTankVolumeStore(initial: String = "") : TankVolumeStore {
    val value = MutableStateFlow(initial)
    override suspend fun read(): String = value.value
    override suspend fun write(raw: String) { value.value = raw }
    override fun observe(): Flow<String> = value
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TankVolumeModule {
    @Binds
    abstract fun bindTankVolumeStore(impl: AuthorTankVolumeStore): TankVolumeStore
}

/**
 * The tank volume, kept in the author's setting. A volume saved by an older fork build in the ledger
 * (`tank_capacity_l`) is moved there once: it fills an empty author field, then leaves the ledger.
 * An old backup brings it back into the ledger, and it is moved again the same way.
 */
@Singleton
open class TankVolume @Inject constructor(private val store: TankVolumeStore, private val db: LedgerDatabase) {
    private val moveLock = Mutex()

    /** Moved in this process: a restore that brings the old key back restarts the process. */
    @Volatile private var moved = false

    open suspend fun liters(): Double? {
        moveLegacy()
        return parse(store.read())
    }

    open suspend fun setLiters(liters: Double?) {
        moveLegacy()
        store.write(liters?.takeIf { it.isFinite() && it > 0.0 }?.let(::format).orEmpty())
    }

    /** Current volume, then every change (also one typed in the author's settings). */
    fun observe(): Flow<Double?> = flow {
        moveLegacy()
        emitAll(store.observe().map(::parse))
    }.distinctUntilChanged()

    private suspend fun moveLegacy() {
        if (moved) return
        moveLock.withLock { if (!moved) moveLegacyLocked() }
    }

    private suspend fun moveLegacyLocked() {
        val settings = db.settingDao()
        val legacy = settings.get(LedgerRepository.KEY_TANK_CAPACITY)
        if (legacy != null) {
            val liters = parse(legacy)
            if (liters != null && parse(store.read()) == null) store.write(format(liters))
            settings.set(LedgerSettingEntity(LedgerRepository.KEY_TANK_CAPACITY, null))
        }
        moved = true
    }

    companion object {
        /** Any positive number; "83", "83.5" and "83,5" alike. */
        fun parse(raw: String?): Double? =
            raw?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }

        /** "83" for a whole number, "83.5" otherwise — as the author's field shows it. */
        fun format(liters: Double): String =
            if (liters == Math.floor(liters) && liters < 1e9) liters.toLong().toString() else liters.toString()
    }
}
