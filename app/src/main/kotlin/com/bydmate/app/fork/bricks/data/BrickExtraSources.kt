package com.bydmate.app.fork.bricks.data

import android.content.Context
import com.bydmate.app.data.dtc.DtcParser
import com.bydmate.app.data.local.entity.ChargeEntity
import com.bydmate.app.data.repository.SettingsRepository
import com.bydmate.app.fork.bricks.BrickExtras
import com.bydmate.app.fork.bricks.CellsReading
import com.bydmate.app.fork.bricks.ChargeLite
import com.bydmate.app.fork.bricks.RangeInputs
import com.bydmate.app.fork.cells.data.CarProfile
import com.bydmate.app.fork.cells.data.CellsConfig
import com.bydmate.app.fork.cells.data.SnapshotSummary
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.home.DayMileage
import com.bydmate.app.ui.home.graphite.GraphiteViewModel
import com.bydmate.app.ui.tech.TyrePressureUnit
import com.bydmate.bricks.ExtraNeed
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest

/** The clock ticker's beat (Ruling 17): trip duration and average speed advance while the car is quiet. */
private const val CLOCK_TICK_MS = 60_000L

/** How far back the last completed charge is looked for. */
private const val LAST_CHARGE_WINDOW_MS = 90L * 24 * 60 * 60 * 1000

/** A completed charge row (ChargeEntity.status). */
private const val COMPLETED = "COMPLETED"

/**
 * fork (bricks): the extra sources a metric may read, each a cold flow that is collected only while a page
 * on screen needs it ([brickExtrasFlow]). Tests and catalog previews use [NONE].
 */
class BrickExtraSources(
    val tripRate: Flow<Double?>,
    val range: Flow<RangeInputs?>,
    val cells: Flow<CellsReading?>,
    val dtcCount: Flow<Int?>,
    val alertCount: Flow<Int?>,
    val lastCharge: Flow<ChargeLite?>,
    val todayKm: Flow<Double?>,
    val clock: Flow<Long>,
) {
    companion object {
        val NONE = BrickExtraSources(
            flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(0L),
        )
    }
}

/** Only the [needs] parts are subscribed; every other part stays null and its source is never collected. */
fun brickExtrasFlow(needs: Set<ExtraNeed>, src: BrickExtraSources): Flow<BrickExtras> {
    fun <T> part(need: ExtraNeed, f: Flow<T>): Flow<T?> = if (need in needs) f else flowOf(null)
    val parts: List<Flow<Any?>> = listOf(
        part(ExtraNeed.TARIFF, src.tripRate),
        part(ExtraNeed.RANGE, src.range),
        part(ExtraNeed.CELLS, src.cells),
        part(ExtraNeed.DTC, src.dtcCount),
        part(ExtraNeed.ALERTS, src.alertCount),
        part(ExtraNeed.LAST_CHARGE, src.lastCharge),
        part(ExtraNeed.TODAY, src.todayKm),
        part(ExtraNeed.CLOCK, src.clock),
    )
    return combine(parts) { v ->
        BrickExtras(
            tripRate = v[0] as Double?,
            range = v[1] as RangeInputs?,
            cells = v[2] as CellsReading?,
            dtcCount = v[3] as Int?,
            alertCount = v[4] as Int?,
            lastCharge = v[5] as ChargeLite?,
            todayKm = v[6] as Double?,
            tickMs = v[7] as Long? ?: 0L,
        )
    }
}

/** The latest diagnostics measurement, only while its collection is on and the profile is the Leopard 5 (Ruling 3). */
fun cellsReading(config: CellsConfig, latest: SnapshotSummary?): CellsReading? =
    if (config.collect && config.profile == CarProfile.LEOPARD5_318 && latest != null) {
        CellsReading(latest.spreadMv, latest.probeMinC, latest.probeMaxC)
    } else {
        null
    }

/** The newest completed charge of [charges] (newest first, as the repository gives them). */
fun chargeLite(charges: List<ChargeEntity>): ChargeLite? =
    charges.firstOrNull { it.status == COMPLETED }?.let { ChargeLite(it.kwhCharged, it.socEnd, it.startTs, it.endTs, it.cost) }

private fun entryPoint(context: Context): BricksDataEntryPoint =
    EntryPointAccessors.fromApplication(context.applicationContext, BricksDataEntryPoint::class.java)

/** A failed read shows «—», it never ends the page's values. */
private fun <T> Flow<T?>.orNullOnError(): Flow<T?> = catch { emit(null) }

/** The live extra sources, from the existing repositories and the Graphite home's range inputs (Ruling 18). */
@OptIn(ExperimentalCoroutinesApi::class)
fun bricksExtraSources(context: Context, graphite: GraphiteViewModel): BrickExtraSources {
    val ep = entryPoint(context)
    val cost = ep.costCalculator()
    val cells = ep.cellsSettings()
    val cellRepo = ep.cellRepository()
    val dtc = ep.dtcScanRepository()
    val alerts = ep.alertCenter()
    val charges = ep.chargeRepository()
    return BrickExtraSources(
        tripRate = combine(TrackingService.sessionStartedAt, cost.pricingVersion) { s, _ -> s }
            .mapLatest<Long?, Double?> { cost.tripRateAt(it ?: System.currentTimeMillis()) }
            .orNullOnError().flowOn(Dispatchers.IO),
        range = combine(
            graphite.consumption, graphite.tankCapacityL, graphite.batteryCapacityKwh, graphite.batteryReservePct,
            ::RangeInputs,
        ),
        cells = combine(cells.config, cellRepo.measurements(1).map { it.firstOrNull() }, ::cellsReading)
            .orNullOnError().flowOn(Dispatchers.IO),
        dtcCount = dtc.last.map<_, Int?> { it?.let { s -> DtcParser.summarize(s.results).found.size } }
            .orNullOnError().flowOn(Dispatchers.Default),
        alertCount = alerts.active.map<_, Int?> { it.size },
        // The window starts at the subscription, so a page shown later looks back from then.
        lastCharge = flow {
            val from = System.currentTimeMillis() - LAST_CHARGE_WINDOW_MS
            emitAll(charges.getChargesByDateRange(from, Long.MAX_VALUE).map(::chargeLite))
        }.orNullOnError().flowOn(Dispatchers.IO),
        todayKm = DayMileage.todayKm,
        clock = flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(CLOCK_TICK_MS)
            }
        },
    )
}

/** Whether the battery diagnostics profile is the Leopard 5 (the L5-only metrics are shown). */
fun bricksLeopard5(context: Context): Flow<Boolean> =
    entryPoint(context).cellsSettings().config.map { it.profile == CarProfile.LEOPARD5_318 }.distinctUntilChanged()

/** Whether tyre pressure is shown in psi (the app's unit setting); bar otherwise. */
fun bricksPsi(context: Context): Flow<Boolean> =
    entryPoint(context).settingsRepository().observeString(SettingsRepository.KEY_PRESSURE_UNIT)
        .map { TyrePressureUnit.fromSetting(it) == TyrePressureUnit.Unit.PSI }
        .catch { emit(false) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
