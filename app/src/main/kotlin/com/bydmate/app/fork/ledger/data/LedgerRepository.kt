package com.bydmate.app.fork.ledger.data

import com.bydmate.app.fork.tank.MemoryTankVolumeStore
import com.bydmate.app.fork.tank.TankVolume
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Suppress("TooManyFunctions") // one getter and setter per ledger setting
@Singleton
open class LedgerRepository @Inject constructor(
    private val db: LedgerDatabase,
    /** The tank volume lives in the author's setting; tests get one in memory. */
    private val tank: TankVolume = TankVolume(MemoryTankVolumeStore(), db),
) {

    open val refuels: RefuelDao get() = db.refuelDao()
    val expenses: ExpenseDao get() = db.expenseDao()
    val categories: ExpenseCategoryDao get() = db.categoryDao()
    private val settings: LedgerSettingDao get() = db.settingDao()

    open suspend fun tankCapacityL(): Double? = tank.liters()

    suspend fun setTankCapacityL(v: Double?) = tank.setLiters(v)

    /** The tank volume and its changes, wherever it was typed (here or in the author's settings). */
    fun observeTankCapacityL(): Flow<Double?> = tank.observe()

    open suspend fun detectThresholdPp(): Int =
        settings.get(KEY_DETECT_THRESHOLD)?.toIntOrNull() ?: DEFAULT_DETECT_THRESHOLD_PP

    suspend fun mismatchThresholdPct(): Double =
        settings.get(KEY_MISMATCH_THRESHOLD)?.toDoubleOrNull() ?: DEFAULT_MISMATCH_THRESHOLD_PCT

    suspend fun setDetectThresholdPp(v: Int) =
        settings.set(LedgerSettingEntity(KEY_DETECT_THRESHOLD, v.toString()))

    suspend fun setMismatchThresholdPct(v: Double) =
        settings.set(LedgerSettingEntity(KEY_MISMATCH_THRESHOLD, v.toString()))

    /** Consumption of the petrol car the summary compares against, l/100 km. */
    suspend fun iceLitersPer100(): Double =
        settings.get(KEY_ICE_L_PER_100)?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: DEFAULT_ICE_L_PER_100

    suspend fun setIceLitersPer100(v: Double) =
        settings.set(LedgerSettingEntity(KEY_ICE_L_PER_100, v.toString()))

    /** Petrol price for that comparison; null = the last confirmed refuel's price. */
    suspend fun icePricePerLiter(): Double? = settings.get(KEY_ICE_PRICE)?.toDoubleOrNull()?.takeIf { it > 0.0 }

    suspend fun setIcePricePerLiter(v: Double?) =
        settings.set(LedgerSettingEntity(KEY_ICE_PRICE, v?.toString()))

    open suspend fun detectorState(): String? = settings.get(KEY_DETECTOR_STATE)

    open suspend fun setDetectorState(json: String?) =
        settings.set(LedgerSettingEntity(KEY_DETECTOR_STATE, json))

    companion object {
        /** Where older builds kept the tank volume; now only read once, to move it to the author's setting. */
        const val KEY_TANK_CAPACITY = "tank_capacity_l"
        const val KEY_DETECT_THRESHOLD = "detect_threshold_pp"
        const val KEY_MISMATCH_THRESHOLD = "mismatch_threshold_pct"
        const val KEY_DETECTOR_STATE = "detector_state"
        const val KEY_ICE_L_PER_100 = "ice_l_per_100"
        const val KEY_ICE_PRICE = "ice_price_per_l"
        const val DEFAULT_ICE_L_PER_100 = 10.0
        const val DEFAULT_DETECT_THRESHOLD_PP = 10
        const val DEFAULT_MISMATCH_THRESHOLD_PCT = 5.0
    }
}
