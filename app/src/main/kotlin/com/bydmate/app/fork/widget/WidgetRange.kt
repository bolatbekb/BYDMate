package com.bydmate.app.fork.widget

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.data.repository.SettingsRepository
import com.bydmate.app.domain.battery.BatteryStateRepository
import com.bydmate.app.fork.ledger.data.LedgerRepository
import com.bydmate.app.fork.mycar.MyCarSettings
import com.bydmate.app.fork.range.ConsumptionStore
import com.bydmate.app.fork.range.RangeCapacity
import com.bydmate.app.fork.range.RangeLive
import com.bydmate.app.fork.range.RangeVariant
import com.bydmate.app.fork.range.RealRange
import com.bydmate.app.fork.range.RealRangePredictor
import com.bydmate.app.fork.range.RecentBlend
import com.bydmate.app.fork.range.RecentConsumption
import com.bydmate.app.fork.range.RecentConsumptionSource
import com.bydmate.app.fork.range.forVariant
import com.bydmate.app.fork.range.usableCapacityKwh
import com.bydmate.app.fork.safeScope
import com.bydmate.app.service.TrackingService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Where the floating widget's range comes from: the car's own number (default) or the BYDMate forecast. */
enum class WidgetRangeSource { CAR, BYDMATE }

/** The widget's range setting: the fork's widget prefs file, «машина» by default. fork-local. */
object WidgetRangePrefs {
    private const val KEY = "range_source"
    @Volatile private var state: MutableStateFlow<WidgetRangeSource>? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(SantaHatPrefs.PREFS, Context.MODE_PRIVATE)

    private fun state(context: Context): MutableStateFlow<WidgetRangeSource> = state ?: synchronized(this) {
        state ?: MutableStateFlow(read(context)).also { state = it }
    }

    private fun read(context: Context): WidgetRangeSource =
        runCatching { prefs(context).getString(KEY, null) }.getOrNull()
            ?.let { raw -> WidgetRangeSource.entries.firstOrNull { it.name == raw } } ?: WidgetRangeSource.CAR

    fun source(context: Context): StateFlow<WidgetRangeSource> = state(context).asStateFlow()

    fun set(context: Context, source: WidgetRangeSource) {
        state(context).value = source
        runCatching { prefs(context).edit().putString(KEY, source.name).apply() }
    }
}

/**
 * What the widget's two range slots show: with [WidgetRangeSource.BYDMATE] and a [forecast], the forecast (an EV
 * shows its total, a PHEV its battery and fuel parts); otherwise — and whenever the forecast is not ready — the car's
 * own numbers, so the widget never goes blank. Returns (main slot km, fuel slot km).
 */
fun widgetRangeShown(
    source: WidgetRangeSource,
    kind: VehicleKind,
    carMainKm: Double?,
    carFuelKm: Int?,
    forecast: RealRange?,
): Pair<Double?, Int?> {
    if (source != WidgetRangeSource.BYDMATE || forecast == null) return carMainKm to carFuelKm
    return if (kind == VehicleKind.HYBRID) {
        (forecast.evKm?.toDouble() ?: carMainKm) to (forecast.fuelKm ?: carFuelKm)
    } else {
        (forecast.totalKm?.toDouble() ?: carMainKm) to carFuelKm
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetRangeDeps {
    fun settingsRepository(): SettingsRepository
    fun myCarSettings(): MyCarSettings
    fun recentConsumptionSource(): RecentConsumptionSource
    fun batteryStateRepository(): BatteryStateRepository
    fun ledgerRepository(): LedgerRepository
}

/**
 * The BYDMate forecast for the widget, computed as the home computes it (MetricSources.forecast): the learned
 * consumption with the «Мой автомобиль» variant (C mixes in the car's recent 50 km), the SoH-adjusted capacity
 * (setting, else the live one), the tank size and the reserve floor, on the live readings. Runs only while the
 * widget shows it (WhileSubscribed); every failed input falls back to «unknown», never a crash. fork-local.
 */
object WidgetRangeForecast {
    private const val TAG = "WidgetRange"
    private const val STOP_MS = 5_000L

    @Volatile private var flowRef: StateFlow<RealRange?>? = null

    fun forecast(context: Context): StateFlow<RealRange?> = flowRef ?: synchronized(this) {
        flowRef ?: build(context.applicationContext).also { flowRef = it }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun build(app: Context): StateFlow<RealRange?> {
        val deps = EntryPointAccessors.fromApplication(app, WidgetRangeDeps::class.java)
        val settings = deps.settingsRepository()
        val store = ConsumptionStore(app.getSharedPreferences(ConsumptionStore.PREFS, Context.MODE_PRIVATE))
        val capacity: Flow<Double?> = settings.observeString(SettingsRepository.KEY_BATTERY_CAPACITY)
            .map { RangeCapacity.resolve(it) }.distinctUntilChanged()
        val once: Flow<Once> = flow {
            emit(
                Once(
                    sohPct = runCatching { deps.batteryStateRepository().refresh().sohPercent?.toDouble() }.getOrNull(),
                    tankL = runCatching { deps.ledgerRepository().tankCapacityL() }.getOrNull() ?: RangeLive.tankL,
                    reservePct = runCatching { settings.getBatteryReservePct() }.getOrDefault(RangeLive.reservePct),
                ),
            )
        }
        val recent: Flow<RecentConsumption> = deps.myCarSettings().rangeVariant.flatMapLatest { v ->
            if (v == RangeVariant.C) deps.recentConsumptionSource().rate else flowOf(RecentConsumption.NONE)
        }
        return combine(TrackingService.lastData, capacity, once, deps.myCarSettings().rangeVariant, recent) { d, cap, o, v, r ->
            runCatching {
                val raw = RangeLive.raw ?: store.model
                val model = RecentBlend.forHome(raw.forVariant(v), r, v)
                RealRangePredictor.compute(
                    model, d?.soc, d?.fuelPercent, usableCapacityKwh(cap ?: d?.batteryCapacityKwh, o.sohPct),
                    o.tankL, d?.evRangeKm, d?.fuelRangeKm, o.reservePct,
                )
            }.onFailure { Log.w(TAG, "forecast failed: ${it.message}") }.getOrNull()
        }
            .distinctUntilChanged()
            .stateIn(safeScope(TAG), SharingStarted.WhileSubscribed(STOP_MS), null)
    }

    private data class Once(val sohPct: Double?, val tankL: Double?, val reservePct: Int)
}

/**
 * The widget's range slots for its composition: (main km, fuel km) from the car's [carMainKm] / [carFuelKm] or the
 * BYDMate forecast, per the setting; the forecast is computed only while «прогноз BYDMate» is chosen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun widgetRangeSlots(kind: VehicleKind, carMainKm: Double?, carFuelKm: Int?): Pair<Double?, Int?> {
    val context = LocalContext.current
    val sourceFlow = remember(context) { WidgetRangePrefs.source(context) }
    val forecastFlow = remember(context) {
        sourceFlow.flatMapLatest { s ->
            if (s == WidgetRangeSource.BYDMATE) WidgetRangeForecast.forecast(context) else flowOf(null)
        }
    }
    val source: State<WidgetRangeSource> = sourceFlow.collectAsState()
    val forecast: State<RealRange?> = forecastFlow.collectAsState(null)
    return widgetRangeShown(source.value, kind, carMainKm, carFuelKm, forecast.value)
}
