package com.bydmate.app.fork.range.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bydmate.app.data.local.dao.TripDao
import com.bydmate.app.data.repository.SettingsRepository
import com.bydmate.app.domain.battery.BatteryStateRepository
import com.bydmate.app.fork.mycar.MyCarSettings
import com.bydmate.app.fork.range.ConsumptionModel
import com.bydmate.app.fork.range.RangeCapacity
import com.bydmate.app.fork.range.RangeCompare
import com.bydmate.app.fork.range.RangeComparison
import com.bydmate.app.fork.range.RangeEstimator
import com.bydmate.app.fork.range.RangeLive
import com.bydmate.app.fork.range.RangeVariant
import com.bydmate.app.fork.range.RecentConsumption
import com.bydmate.app.fork.range.RecentConsumptionSource
import com.bydmate.app.fork.range.parseReservePct
import com.bydmate.app.fork.range.toConsumption
import com.bydmate.app.fork.range.usableCapacityKwh
import com.bydmate.app.service.TrackingService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * What the «Прогноз запаса хода» table shows: both forecasts, the car, the raw model (rates, history) and the car's
 * own recent 50-km consumption ([recent], for its row's rate column).
 */
data class RangeTable(
    val comparison: RangeComparison,
    val raw: ConsumptionModel,
    val liveFuelPercent: Int?,
    val recent: RecentConsumption = RecentConsumption.NONE,
)

/**
 * «Мой автомобиль» › «Прогноз запаса хода»: folds the last 90 days of trips into both variants (as the home does),
 * runs the forecast with each against the live car data, live as the trips, the readings, the battery setting or
 * the typed reserve / tank change. A failure shows «—» (null) and the table retries while open, never a crash.
 * fork-local.
 */
@HiltViewModel
class RangeForecastViewModel @Inject constructor(
    tripDao: TripDao,
    settings: SettingsRepository,
    private val myCar: MyCarSettings,
    recentConsumption: RecentConsumptionSource,
    batteryState: BatteryStateRepository,
) : ViewModel() {

    /** The «Мой автомобиль» fields as typed (reserve %, tank L). */
    private data class Inputs(val reserveText: String, val tankText: String)

    /** The live car readings the table needs. */
    private data class Live(val soc: Int?, val fuelPercent: Int?, val evKm: Int?, val fuelKm: Int?, val capacityKwh: Double?)

    private val inputs = MutableStateFlow<Inputs?>(null)

    val variant: StateFlow<RangeVariant> = myCar.rangeVariant

    fun select(v: RangeVariant) = myCar.setRangeVariant(v)

    fun setInputs(reserveText: String, tankText: String) {
        inputs.value = Inputs(reserveText, tankText)
    }

    private val live = TrackingService.lastData
        .map { d -> Live(d?.soc, d?.fuelPercent, d?.evRangeKm, d?.fuelRangeKm, d?.batteryCapacityKwh) }
        .distinctUntilChanged()

    /** Variant B's capacity: the «Мой автомобиль» value when set, else unknown (the same rule as the home). */
    private val capacity: Flow<Double?> = settings.observeString(SettingsRepository.KEY_BATTERY_CAPACITY)
        .onEach { RangeLive.capacitySetting = it }
        .map { RangeCapacity.resolve(it) }
        .distinctUntilChanged()

    /**
     * SoH, read once: the EV column stands on the SoH-adjusted usable capacity, as the home's forecast does
     * (MetricSources.forecast; car 2026-12-10: the table showed 65 km EV where the home and the tiles showed 62).
     */
    private val soh: Flow<Double?> = flow { emit(runCatching { batteryState.refresh().sohPercent?.toDouble() }.getOrNull()) }

    private val capacityAndSoh: Flow<Pair<Double?, Double?>> = combine(capacity, soh) { c, h -> c to h }

    private val raw = combine(
        tripDao.getByDateRange(
            ZonedDateTime.now(ZoneId.systemDefault()).minusDays(WINDOW_DAYS).toInstant().toEpochMilli(),
            Long.MAX_VALUE,
        ),
        capacity,
    ) { trips, cap -> RangeEstimator.fromTrips(trips.asReversed().map { it.toConsumption() }, cap) } // newest-first → oldest-first

    val table: StateFlow<RangeTable?> = combine(
        raw, inputs.filterNotNull(), live, capacityAndSoh, recentConsumption.rate,
    ) { m, i, l, capSoh, recent ->
        val (cap, sohPct) = capSoh
        val tank = i.tankText.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
        val t: RangeTable? = RangeTable(
            // the EV column as the home shows it: the setting, else the live reading's capacity, SoH-adjusted
            RangeCompare.compute(
                m, l.soc, l.fuelPercent, usableCapacityKwh(cap ?: l.capacityKwh, sohPct), tank, l.evKm, l.fuelKm,
                parseReservePct(i.reserveText),
                recent,
            ),
            m,
            l.fuelPercent,
            recent,
        )
        t
    }
        .retryWhen { e, _ ->
            Log.w(TAG, "range forecast table failed, retrying: ${e.message}", e)
            emit(null)
            delay(RETRY_MS)
            true
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private companion object {
        const val TAG = "RangeForecastVM"
        const val WINDOW_DAYS = 90L
        const val RETRY_MS = 3_000L
    }
}
