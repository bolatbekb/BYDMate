package com.bydmate.app.fork.range.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bydmate.app.data.local.dao.TripDao
import com.bydmate.app.data.repository.SettingsRepository
import com.bydmate.app.fork.ledger.data.LedgerRepository
import com.bydmate.app.fork.mycar.MyCarSettings
import com.bydmate.app.fork.range.ConsumptionModel
import com.bydmate.app.fork.range.ConsumptionStore
import com.bydmate.app.fork.range.RangeCapacity
import com.bydmate.app.fork.range.RangeLive
import com.bydmate.app.fork.range.RangeProducer
import com.bydmate.app.fork.range.RangeVariant
import com.bydmate.app.fork.range.RecentBlend
import com.bydmate.app.fork.range.RecentConsumptionSource
import com.bydmate.app.fork.range.forVariant
import com.bydmate.app.fork.range.toConsumption
import com.bydmate.app.fork.tank.TankCurveSource
import com.bydmate.app.ui.home.graphite.GraphiteWarm
import com.bydmate.bricks.TankCurve
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * The one source of the honest-range inputs for every fork home — retro (Kenwood/Onkyo/C-Drive), «Конструктор»,
 * Graphite and «Слои». It gives the driver's learned consumption with the «Мой автомобиль» variant applied, the
 * battery capacity, the reserve floor and the tank size; a skin feeds these to [RealRangePredictor] to show our
 * forecast beside the car's own number. The classic STANDARD home keeps the car's numbers as they are. fork-owned.
 */
@HiltViewModel
@Suppress("LongParameterList") // Hilt constructor injection
class HomeRangeViewModel @Inject constructor(
    tripDao: TripDao,
    settings: SettingsRepository,
    ledger: LedgerRepository,
    myCar: MyCarSettings,
    tankCurveSource: TankCurveSource,
    recentConsumption: RecentConsumptionSource,
    @ApplicationContext ctx: Context,
) : ViewModel() {
    private val prefs = ctx.getSharedPreferences(ConsumptionStore.PREFS, Context.MODE_PRIVATE)
    private val consumptionStore = ConsumptionStore(prefs)

    /** The learned litres-by-tank-% curve (null until there is one): litres in the tank in every theme. */
    val tankCurve: StateFlow<TankCurve?> = tankCurveSource.curve

    /** Tank size, litres (null until known); the home's fuel forecast and the trip log share it. */
    val tankL: StateFlow<Double?> = flow { emit(runCatching { ledger.tankCapacityL() }) }
        .onEach { r -> r.onSuccess { GraphiteWarm.tankL = it } } // a cleared capacity (null) is forgotten too
        .map { it.getOrNull() }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GraphiteWarm.tankL)

    /** Battery capacity from «Мой автомобиль», kWh (null when unset). */
    val capacityKwh: StateFlow<Double?> = flow { emit(runCatching { settings.getBatteryCapacity() }.getOrNull()) }
        .onEach { v -> v?.let { GraphiteWarm.capacityKwh = it } }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GraphiteWarm.capacityKwh)

    /** EV reserve floor (%), set in «Мой автомобиль»; the honest range keeps it under the engine on a hybrid. */
    val reservePct: StateFlow<Int> =
        flow { emit(runCatching { settings.getBatteryReservePct() }.getOrDefault(RangeLive.DEFAULT_RESERVE_PCT)) }
            .onEach { RangeLive.reservePct = it }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RangeLive.DEFAULT_RESERVE_PCT)

    /**
     * The driver's learned consumption from ~90 days of trips; persisted (both variants) so it's ready on the first
     * frame. The one place the «Мой автомобиль» variant applies: every consumer gets the chosen variant's L/km.
     * The A/B comparison in «Мой автомобиль» reads the pure history ([RangeLive.raw]), never this blend.
     */
    private val learned: StateFlow<ConsumptionModel> = combine(
        tripDao.getByDateRange(
            ZonedDateTime.now(ZoneId.systemDefault()).minusDays(CONSUMPTION_WINDOW_DAYS).toInstant().toEpochMilli(),
            Long.MAX_VALUE,
        ),
        // Variant B's capacity: the «Мой автомобиль» value when set, else unknown (RangeCapacity)
        settings.observeString(SettingsRepository.KEY_BATTERY_CAPACITY)
            .onEach { RangeLive.capacitySetting = it }
            .map { RangeCapacity.resolve(it) }
            .distinctUntilChanged(),
        myCar.rangeVariant,
    ) { trips, capacity, variant ->
        // getByDateRange is newest-first (ORDER BY start_ts DESC); fold oldest→newest so the EWMA
        // weights recent trips most.
        RangeProducer.produce(trips.asReversed().map { it.toConsumption() }, capacity, variant)
            .also { consumptionStore.model = it.raw; RangeLive.raw = it.raw }
            .shown
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000),
            consumptionStore.model.forVariant(myCar.rangeVariant.value),
        )

    /**
     * What every fork home's forecast uses: the chosen variant. C ([RangeVariant.C]) mixes the car's own recent
     * 50-km consumption into A's history ([RecentBlend]); A and Б are pure history. The car's recent consumption is
     * polled only while C is chosen (nothing runs for a value no one shows); with no recent value C equals A.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val consumption: StateFlow<ConsumptionModel> = myCar.rangeVariant
        .flatMapLatest { variant ->
            if (variant == RangeVariant.C) {
                combine(learned, recentConsumption.rate) { model, recent -> RecentBlend.forHome(model, recent, variant) }
            } else {
                learned
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), learned.value)

    private companion object {
        const val CONSUMPTION_WINDOW_DAYS = 90L
    }
}
