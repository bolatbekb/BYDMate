package com.bydmate.app.fork.range.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bydmate.app.data.local.dao.TripDao
import com.bydmate.app.data.repository.parseNumericSetting
import com.bydmate.app.fork.mycar.MyCarSettings
import com.bydmate.app.fork.range.ConsumptionModel
import com.bydmate.app.fork.range.RangeCompare
import com.bydmate.app.fork.range.RangeComparison
import com.bydmate.app.fork.range.RangeEstimator
import com.bydmate.app.fork.range.RangeVariant
import com.bydmate.app.fork.range.parseReservePct
import com.bydmate.app.fork.range.toConsumption
import com.bydmate.app.service.TrackingService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/** What the «Прогноз запаса хода» table shows: both forecasts, the car, and the raw model (rates, history). */
data class RangeTable(val comparison: RangeComparison, val raw: ConsumptionModel, val liveFuelPercent: Int?)

/**
 * «Мой автомобиль» › «Прогноз запаса хода»: folds the last 90 days of trips into both variants (as the home does),
 * runs the forecast with each against the live car data, live as the trips, the readings or the typed battery /
 * reserve / tank change. A failure shows «—» (null), never a crash. fork-local.
 */
@HiltViewModel
class RangeForecastViewModel @Inject constructor(
    tripDao: TripDao,
    private val myCar: MyCarSettings,
) : ViewModel() {

    /** The «Мой автомобиль» fields as typed (battery kWh, reserve %, tank L). */
    private data class Inputs(val capacityText: String, val reserveText: String, val tankText: String)

    /** The live car readings the table needs. */
    private data class Live(val soc: Int?, val fuelPercent: Int?, val evKm: Int?, val fuelKm: Int?, val capacityKwh: Double?)

    private val inputs = MutableStateFlow<Inputs?>(null)

    val variant: StateFlow<RangeVariant> = myCar.rangeVariant

    fun select(v: RangeVariant) = myCar.setRangeVariant(v)

    fun setInputs(capacityText: String, reserveText: String, tankText: String) {
        inputs.value = Inputs(capacityText, reserveText, tankText)
    }

    private val live = TrackingService.lastData
        .map { d -> Live(d?.soc, d?.fuelPercent, d?.evRangeKm, d?.fuelRangeKm, d?.batteryCapacityKwh) }
        .distinctUntilChanged()

    private val capacity = combine(inputs.filterNotNull(), live) { i, l ->
        i.capacityText.parseNumericSetting()?.takeIf { it.isFinite() && it > 0.0 } ?: l.capacityKwh
    }.distinctUntilChanged()

    private val raw = combine(
        tripDao.getByDateRange(
            ZonedDateTime.now(ZoneId.systemDefault()).minusDays(WINDOW_DAYS).toInstant().toEpochMilli(),
            Long.MAX_VALUE,
        ),
        capacity,
    ) { trips, cap -> RangeEstimator.fromTrips(trips.asReversed().map { it.toConsumption() }, cap) } // newest-first → oldest-first

    val table: StateFlow<RangeTable?> = combine(raw, inputs.filterNotNull(), live, capacity) { m, i, l, cap ->
        val tank = i.tankText.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
        val t: RangeTable? = RangeTable(
            RangeCompare.compute(m, l.soc, l.fuelPercent, cap, tank, l.evKm, l.fuelKm, parseReservePct(i.reserveText)),
            m,
            l.fuelPercent,
        )
        t
    }
        .catch { e ->
            Log.w(TAG, "range forecast table failed: ${e.message}", e)
            emit(null)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private companion object {
        const val TAG = "RangeForecastVM"
        const val WINDOW_DAYS = 90L
    }
}
