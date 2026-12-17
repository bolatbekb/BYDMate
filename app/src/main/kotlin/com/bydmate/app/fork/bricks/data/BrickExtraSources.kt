@file:Suppress("TooManyFunctions") // one small cold-flow builder per extra source

package com.bydmate.app.fork.bricks.data

import com.bydmate.app.data.autoservice.Pm25
import android.content.Context
import android.util.Log
import com.bydmate.app.data.dtc.DtcParser
import com.bydmate.app.data.dtc.DtcSavedScan
import com.bydmate.app.data.local.entity.ChargeEntity
import com.bydmate.app.data.repository.SettingsRepository
import com.bydmate.app.fork.metrics.MetricExtras
import com.bydmate.app.fork.metrics.CellsReading
import com.bydmate.app.fork.metrics.ChargeLite
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.fork.air.AirTrackSettings
import com.bydmate.app.fork.bricks.warmPart
import com.bydmate.app.fork.cells.data.CellsConfig
import com.bydmate.app.fork.cells.data.SnapshotSummary
import com.bydmate.app.fork.fidprobe.FrontierSignal
import com.bydmate.app.fork.cells.motors.MotorTemps
import com.bydmate.app.fork.range.RangeInputs
import com.bydmate.app.fork.range.ui.HomeRangeViewModel
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.home.DayMileage
import com.bydmate.app.ui.tech.TyrePressureUnit
import com.bydmate.bricks.ExtraNeed
import com.bydmate.bricks.litresPer100
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen

/** The clock ticker's beat (Ruling 17): trip duration and average speed advance while the car is quiet. */
private const val CLOCK_TICK_MS = 60_000L

/** How far back the last completed charge is looked for. */
private const val LAST_CHARGE_WINDOW_MS = 90L * 24 * 60 * 60 * 1000

/** How often the coolant is read while shown: the «Топливо» card's pace. */
private const val COOLANT_POLL_MS = 5_000L

/** The week of `phev.fuelWeek`: trips started this far back. */
private const val FUEL_WEEK_MS = 7L * 24 * 60 * 60 * 1000

/** A completed charge row (ChargeEntity.status). */
private const val COMPLETED = "COMPLETED"

/**
 * fork (bricks): the extra sources a metric may read, each a cold flow that is collected only while a page
 * on screen needs it ([brickExtrasFlow]). Tests and catalog previews use [NONE].
 */
@Suppress("LongParameterList") // one flow per lazy extra source, built in one place
class BrickExtraSources(
    val tripRate: Flow<Double?>,
    val range: Flow<RangeInputs?>,
    val cells: Flow<CellsReading?>,
    val dtcCount: Flow<Int?>,
    val alertCount: Flow<Int?>,
    val lastCharge: Flow<ChargeLite?>,
    val todayKm: Flow<Double?>,
    val clock: Flow<Long>,
    val coolant: Flow<Int?> = flowOf(null),
    val fuelWeek: Flow<Double?> = flowOf(null),
    val motorTemps: Flow<MotorTemps?> = flowOf(null),
    /** PM2.5 for the status line pill, polled once a minute while collected; null = no sensor or no reading. */
    val pm25: Flow<Pm25?> = flowOf(null),
) {
    companion object {
        val NONE = BrickExtraSources(
            flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(0L),
        )
    }
}

/** Only the [needs] parts are subscribed; every other part stays null and its source is never collected. */
fun brickExtrasFlow(needs: Set<ExtraNeed>, src: BrickExtraSources): Flow<MetricExtras> {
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
        part(ExtraNeed.COOLANT, src.coolant),
        part(ExtraNeed.FUEL_WEEK, src.fuelWeek),
        part(ExtraNeed.MOTOR_TEMPS, src.motorTemps),
    )
    return combine(parts) { v ->
        MetricExtras(
            tripRate = v[0] as Double?,
            range = v[1] as RangeInputs?,
            cells = v[2] as CellsReading?,
            dtcCount = v[3] as Int?,
            alertCount = v[4] as Int?,
            lastCharge = v[5] as ChargeLite?,
            todayKm = v[6] as Double?,
            tickMs = v[7] as Long? ?: 0L,
            coolantC = v[8] as Int?,
            fuelWeekL100 = v[9] as Double?,
            motorTemps = v[10] as MotorTemps?,
        )
    }
}

/** The latest diagnostics measurement, only while cell collection is on (the model no longer gates it). */
fun cellsReading(config: CellsConfig, latest: SnapshotSummary?): CellsReading? =
    if (config.collect && latest != null) {
        CellsReading(latest.spreadMv, latest.probeMinC, latest.probeMaxC)
    } else {
        null
    }

/**
 * Modules with errors in the last scan; null («—») without a scan or when an erase of unknown outcome ran
 * after it (the author's «erased since the scan» rule: the list may be out of date until a new scan).
 */
fun dtcCount(last: DtcSavedScan?, erasedAt: Long?): Int? = when {
    last == null -> null
    erasedAt != null && erasedAt >= last.at -> null
    else -> DtcParser.summarize(last.results).found.size
}

/** The newest completed charge of [charges] (newest first, as the repository gives them). */
fun chargeLite(charges: List<ChargeEntity>): ChargeLite? =
    charges.firstOrNull { it.status == COMPLETED }?.let { ChargeLite(it.kwhCharged, it.socEnd, it.startTs, it.endTs, it.cost) }

private fun entryPoint(context: Context): BricksDataEntryPoint =
    EntryPointAccessors.fromApplication(context.applicationContext, BricksDataEntryPoint::class.java)

private const val TAG = "BricksData"

/** The first retry after a failed read waits this long, each next one this much more. */
private const val RETRY_STEP_MS = 2_000L

/** The longest wait between retries. */
private const val RETRY_MAX_MS = 30_000L

/** The wait before retry number [attempt] (0-based): 2, 4, 6 … s, at most 30 s. */
internal fun retryDelayMs(attempt: Long): Long = minOf(RETRY_MAX_MS, RETRY_STEP_MS * (attempt + 1))

/**
 * A failed read is logged and shows [fallback] («—» for null) while the source is retried, with a growing
 * pause ([retryDelayMs]), so one database hiccup never ends the page's values for good.
 */
internal fun <T> Flow<T>.retrying(what: String, fallback: T): Flow<T> = retryWhen { cause, attempt ->
    if (cause is CancellationException) return@retryWhen false
    Log.w(TAG, "$what failed, retry ${attempt + 1}", cause)
    emit(fallback)
    delay(retryDelayMs(attempt))
    true
}

/**
 * The tariff of the trip under way: the rate at the session start (now without one), re-read when the
 * session or the prices change. A failed read is «—» until the next change; the flow itself goes on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun tripRateFlow(
    sessionStartedAt: Flow<Long?>,
    pricingVersion: Flow<Long>,
    now: () -> Long = System::currentTimeMillis,
    rateAt: suspend (Long) -> Double,
): Flow<Double?> = combine(sessionStartedAt, pricingVersion) { s, _ -> s }.mapLatest { started ->
    try {
        rateAt(started ?: now())
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { // any failed read is «—», not a crash
        Log.w(TAG, "trip rate failed", e)
        null
    }
}

/**
 * Coolant °C, read every [pollMs] by [read] (the existing [com.bydmate.app.fork.cells.coolant.CoolantReader],
 * a getInt only) while [visible] holds (the frontier resolver found COOLANT_C); null elsewhere, without a single
 * read. A failed read is null.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun coolantFlow(
    visible: Flow<Boolean>,
    pollMs: Long = COOLANT_POLL_MS,
    read: suspend () -> Int?,
): Flow<Int?> = visible.distinctUntilChanged().flatMapLatest { on ->
    if (!on) {
        flowOf(null)
    } else {
        flow {
            while (true) {
                emit(
                    try {
                        read()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { // a failed read is «—»
                        Log.w(TAG, "coolant failed", e)
                        null
                    },
                )
                delay(pollMs)
            }
        }
    }
}

/**
 * The live extra sources, from the existing repositories and the one shared honest-range source (Ruling 18). Each but
 * the clock starts warm ([warmPart]): with its last value, so the page never waits for its slowest source.
 */
fun bricksExtraSources(context: Context, range: HomeRangeViewModel): BrickExtraSources {
    val ep = entryPoint(context)
    val cost = ep.costCalculator()
    val cells = ep.cellsSettings()
    val cellRepo = ep.cellRepository()
    val dtc = ep.dtcScanRepository()
    val alerts = ep.alertCenter()
    val charges = ep.chargeRepository()
    val coolant = ep.coolantReader()
    val trips = ep.tripRepository()
    val frontier = ep.frontierResolverManager()
    // Coolant shows when the frontier resolver found COOLANT_C on this car (demo: always), not by a manual model.
    val coolantVisible = if (DemoMode.isOn(context)) flowOf(true) else frontier.acceptedFlow(FrontierSignal.COOLANT_C)
    return BrickExtraSources(
        tripRate = tripRateFlow(TrackingService.sessionStartedAt, cost.pricingVersion) { cost.tripRateAt(it) }
            .flowOn(Dispatchers.IO).warmPart(ExtraNeed.TARIFF),
        range = combine(
            range.consumption, range.tankL, range.capacityKwh, range.reservePct,
            range.tankCurve,
            ::RangeInputs,
        ).warmPart(ExtraNeed.RANGE),
        cells = combine(cells.config, cellRepo.measurements(1).map { it.firstOrNull() }, ::cellsReading)
            .retrying("cells", null).flowOn(Dispatchers.IO).warmPart(ExtraNeed.CELLS),
        dtcCount = combine(dtc.last, dtc.erasedAt, ::dtcCount).retrying("dtc", null).flowOn(Dispatchers.Default)
            .warmPart(ExtraNeed.DTC),
        alertCount = alerts.active.map<_, Int?> { it.size }.retrying("alerts", null).warmPart(ExtraNeed.ALERTS),
        // The window starts at the subscription, so a page shown later looks back from then.
        lastCharge = flow {
            val from = System.currentTimeMillis() - LAST_CHARGE_WINDOW_MS
            emitAll(charges.getChargesByDateRange(from, Long.MAX_VALUE).map(::chargeLite))
        }.retrying("last charge", null).flowOn(Dispatchers.IO).warmPart(ExtraNeed.LAST_CHARGE),
        todayKm = DayMileage.todayKm.warmPart(ExtraNeed.TODAY),
        clock = flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(CLOCK_TICK_MS)
            }
        },
        coolant = coolantFlow(coolantVisible) { coolant.readC() }
            .flowOn(Dispatchers.IO).warmPart(ExtraNeed.COOLANT),
        // Trips since a week before the subscription; each new trip re-reads, the window from that moment.
        fuelWeek = flow {
            emitAll(
                trips.getTripsByDateRange(System.currentTimeMillis() - FUEL_WEEK_MS, Long.MAX_VALUE)
                    .map { list -> litresPer100(list.map(::tripLite), System.currentTimeMillis()) },
            )
        }.retrying("fuel week", null).flowOn(Dispatchers.IO).warmPart(ExtraNeed.FUEL_WEEK),
        // the one source of motor °C by the chosen car (Leopard 5: polled only while a page shows one); it restarts
        // empty (NONE) after 5 s unwatched, so a reopened page keeps the last reading until the first poll answers
        motorTemps = ep.motorTempsSource().temps.warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == MotorTemps.NONE }),
        // one PM2.5 poll for the status pill and the Graphite tile, once a minute; a failed or empty read is null
        // (the pill / tile then write «—» on a car whose sensor has answered before); no reading is kept
        pm25 = if (DemoMode.isOn(context)) flowOf(DEMO_PM25) else pm25Flow { ep.pm25Reader().read() }
            .onEach { AirTrackSettings.onReading(context, it) } // marks the sensor as present for good
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO),
    )
}

/** The demo car's PM2.5: a clean cabin, a moderate street. */
private val DEMO_PM25 = Pm25(inside = 12, outside = 35, levelIn = 1, levelOut = 3)

/** PM2.5 is read on demand like the «Техника» screen does: once a minute; a failed read is null. */
private const val PM25_POLL_MS = 60_000L

internal fun pm25Flow(pollMs: Long = PM25_POLL_MS, read: suspend () -> Pm25?): Flow<Pm25?> = flow {
    while (true) {
        emit(
            try {
                read()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { // a failed read is no pill, not a crash
                Log.w(TAG, "pm25 failed", e)
                null
            },
        )
        delay(pollMs)
    }
}

/** Whether the cell-diagnostics metrics are offered now: cell collection is on (the model no longer gates it). */
fun bricksCellDiagNow(context: Context): Boolean = entryPoint(context).cellsSettings().config.value.collect

/** Whether the cell-diagnostics metrics are offered: cell collection on. */
fun bricksCellDiag(context: Context): Flow<Boolean> =
    entryPoint(context).cellsSettings().config.map { it.collect }.distinctUntilChanged()

/** Whether tyre pressure is shown in psi (the app's unit setting); bar otherwise. */
fun bricksPsi(context: Context): Flow<Boolean> =
    entryPoint(context).settingsRepository().observeString(SettingsRepository.KEY_PRESSURE_UNIT)
        .map { TyrePressureUnit.fromSetting(it) == TyrePressureUnit.Unit.PSI }
        .retrying("pressure unit", false)
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)
