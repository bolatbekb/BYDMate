package com.bydmate.app.fork.tank

import androidx.room.withTransaction
import com.bydmate.app.fork.ledger.data.LedgerDatabase
import com.bydmate.app.fork.ledger.data.LedgerSettingEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

/** Tank curve settings: tank volume ([tankL]), reset time, and the volume the observations belong to. */
data class TankCurveSettings(val tankL: Double?, val resetMs: Long, val volumeL: Double?)

/** The tank curve's keys in the ledger settings (`ledger_settings`); the tank volume itself is the author's setting. */
@Singleton
class TankCurveStore @Inject constructor(private val db: LedgerDatabase, private val tank: TankVolume) {
    private val settings get() = db.settingDao()

    /**
     * Tank volume (the author's setting, [TankVolume]) and the curve's reset state. The reset time and the
     * curve's volume are read together: a restart writes both in one transaction, so separate reads could
     * pair the new volume with the old reset time. Repeats are dropped.
     */
    fun settings(): Flow<TankCurveSettings> = combine(
        tank.observe(),
        settings.observe(listOf(KEY_RESET, KEY_VOLUME)),
    ) { tankL, rows ->
        val v = rows.associate { it.key to it.value }
        TankCurveSettings(
            tankL = tankL,
            resetMs = v[KEY_RESET]?.toLongOrNull() ?: 0L,
            volumeL = v[KEY_VOLUME]?.toDoubleOrNull(),
        )
    }.distinctUntilChanged()

    /** Observations up to this moment are ignored (0 = never reset). */
    suspend fun resetMs(): Long = settings.get(KEY_RESET)?.toLongOrNull() ?: 0L

    suspend fun setResetMs(ms: Long) = settings.set(LedgerSettingEntity(KEY_RESET, ms.toString()))

    /** Tank volume the curve's observations belong to (null until a volume was first seen). */
    suspend fun volumeL(): Double? = settings.get(KEY_VOLUME)?.toDoubleOrNull()

    /** The first tank volume ever seen: the curve keeps every observation so far. */
    suspend fun setVolumeL(volumeL: Double) = settings.set(LedgerSettingEntity(KEY_VOLUME, volumeL.toString()))

    /** The tank volume changed to [volumeL]: the curve starts over from [nowMs] (both keys at once). */
    suspend fun restart(volumeL: Double, nowMs: Long) = db.withTransaction {
        settings.set(LedgerSettingEntity(KEY_VOLUME, volumeL.toString()))
        settings.set(LedgerSettingEntity(KEY_RESET, nowMs.toString()))
    }

    companion object {
        const val KEY_RESET = "tank_curve_reset_ms"
        const val KEY_VOLUME = "tank_curve_volume_l"
    }
}
