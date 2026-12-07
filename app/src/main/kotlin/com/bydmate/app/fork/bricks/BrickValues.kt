package com.bydmate.app.fork.bricks

import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.fork.bricks.data.BrickExtraSources
import com.bydmate.app.fork.bricks.data.brickExtrasFlow
import com.bydmate.app.fork.metrics.MetricExtras
import com.bydmate.app.fork.metrics.MetricInputs
import com.bydmate.app.fork.metrics.MetricSources
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.app.ui.home.HOME_SAMPLE_MS
import com.bydmate.app.ui.home.sampleBuild
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.extraNeeds
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * The values of [keys], at most once a second, off Main, emitted only when they changed. Only the extra
 * [sources] the keys need are subscribed (Ruling 17); the clock's beat refreshes the time-based metrics.
 */
fun brickValuesFlow(
    state: Flow<DashboardUiState>,
    keys: Set<String>,
    sources: BrickExtraSources = BrickExtraSources.NONE,
    context: CoroutineContext = Dispatchers.Default,
    extraKeys: Set<String> = keys,
): Flow<Map<String, MetricValue?>> = brickValuesFlow(
    state, TrackingService.lastData, TrackingService.tripDistanceKm, TrackingService.tripKwhConsumed,
    TrackingService.sessionStartedAt, keys, sources, context, tripFuel, extraKeys,
)

/** One trip-fuel baseline for the process: a page change keeps the trip's start. */
private val tripFuel = FuelTripBaseline()

/**
 * [brickValuesFlow] over given live sources (tests feed their own). Every build feeds [fuel] with the trip
 * km and the fuel counter, whatever the keys, so the trip's baseline is kept while any page is on screen.
 * [extraKeys] (the drawn metrics) pick which lazy sources are subscribed; [keys] (every enabled metric)
 * are still all read, so a size-hidden metric loses only its source, never a value a brick would draw.
 */
@Suppress("LongParameterList") // the five live inputs, the keys, the sources, the context, the baseline, the drawn keys
internal fun brickValuesFlow(
    state: Flow<DashboardUiState>,
    live: Flow<DiParsData?>,
    tripKm: Flow<Double?>,
    tripKwh: Flow<Double?>,
    sessionStartedAt: Flow<Long?>,
    keys: Set<String>,
    sources: BrickExtraSources,
    context: CoroutineContext,
    fuel: FuelTripBaseline = FuelTripBaseline(),
    extraKeys: Set<String> = keys,
): Flow<Map<String, MetricValue?>> =
    combine(state, live, tripKm, tripKwh, sessionStartedAt, brickExtrasFlow(extraNeeds(extraKeys), sources)) { v ->
        @Suppress("UNCHECKED_CAST")
        MetricInputs(
            v[0] as DashboardUiState, v[1] as DiParsData?, v[2] as Double?, v[3] as Double?, v[4] as Long?,
            System.currentTimeMillis(), v[5] as MetricExtras,
        )
    }.sampleBuild(HOME_SAMPLE_MS, context) { i ->
        val trip = fuel.update(
            i.tripKm ?: i.state.tripDistanceKm, i.state.fuelTotalL ?: i.live?.fuelTotalL, i.sessionStartedAt,
        )
        MetricSources.snapshot(keys, i.copy(fuelTripL100 = trip))
    }
