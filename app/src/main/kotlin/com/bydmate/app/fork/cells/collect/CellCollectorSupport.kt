// why: a cohesive set of cell-collector helpers (plus the small CellAutoStop decider); splitting adds no clarity.
@file:Suppress("TooManyFunctions")

package com.bydmate.app.fork.cells.collect

import android.util.Log
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.fork.cells.data.CarProfile
import com.bydmate.app.fork.cells.data.CellBlob
import com.bydmate.app.fork.cells.data.CellSnapshotEntity
import com.bydmate.app.fork.cells.data.CellsConfig
import com.bydmate.app.fork.cells.data.CellsError
import com.bydmate.app.fork.cells.data.CellsSettings
import com.bydmate.app.fork.cells.data.StreamState
import com.bydmate.app.fork.cells.stream.CellReading
import kotlinx.coroutines.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAG = "CellCollector"
private const val NOMINAL_CELL_V = 3.2
private const val WH_PER_KWH = 1000.0
private const val TENTHS = 10.0
private const val DAY_MS = 86_400_000L
private const val FULL_WRITE_GAP_MS = 60_000L
private const val FULL_SOC = 100
private const val COLD_C = 10
private const val REST_FULL_MIN = 60
private const val CHARGING_STATUS = 2
private const val GEAR_D = 4
private val CELL_MV = 2000..4000
private val PROBE_C = -40..125

/** Same ignition rule as the author's LoopFsm.classify: powerState when known, else D or moving. */
fun liveSampleOf(d: DiParsData, wallMs: Long, elapsedMs: Long): LiveSample = LiveSample(
    wallMs = wallMs,
    elapsedMs = elapsedMs,
    powerOn = d.powerState?.let { it in 1..2 } ?: (d.gear == GEAR_D || (d.speed ?: 0) > 0),
    soc = d.soc,
    currentA = d.hvCurrent,
    packV = d.hvVoltage,
    charging = d.chargingStatus == CHARGING_STATUS,
)

/** 1C in amps, to 0.1 A: the capacity over the pack's nominal voltage ([cells] LFP cells of 3.2 V). 31.8 kWh, 184 cells → 54.0 A. */
fun oneCAmps(capacityKwh: Double, cells: Int): Double =
    (capacityKwh * WH_PER_KWH / (cells.coerceAtLeast(1) * NOMINAL_CELL_V) * TENTHS).roundToInt() / TENTHS

/** R24: every cell within 2000..4000 mV and every probe within −40..125 °C, else the reading is not stored. */
internal fun saneReading(r: CellReading.Complete): Boolean =
    r.cellsMv.isNotEmpty() && r.cellsMv.all { it in CELL_MV } && r.probesC.all { it in PROBE_C }

/**
 * Reason to auto-stop cell collection: the car's stream never came (NO_STREAM, already graced 60 s by
 * [com.bydmate.app.fork.cells.data.StreamHealth]) → the pack has no cell stream here; or the declared counts
 * are inconsistent (UNSUPPORTED) → malformed. Helper/listen failures are infrastructure, not the car — no stop.
 */
fun cellsAutoStopReason(state: StreamState): CellsError? = when (state) {
    StreamState.NO_STREAM -> CellsError.NOT_FOUND
    StreamState.UNSUPPORTED -> CellsError.MALFORMED
    else -> null
}

/**
 * fork: the auto-stop decision for background cell collection. Pulled out of [CellCollector]'s watcher so the
 * arming and grace logic is unit-testable. Stateful: [decide] is called once per combined (stream, config, window)
 * emission, in order, by the single collector coroutine.
 *
 * It fires ONLY while collection is on AND the battery-check window is closed — an open window is an active
 * diagnostic session the driver is watching, so the stream is never cut there (this is also how a slow stream,
 * e.g. the Leopard 8 pack that has never been captured, gets the time to come up). [CellsError.NOT_FOUND]
 * (no frames) waits a fresh [graceMs] after background collection (re-)arms; the long grace means a slow-starting
 * stream is not killed early. [CellsError.MALFORMED] (the pack declares inconsistent counts) is a definite answer
 * and stops at once.
 */
class CellAutoStop(private val graceMs: Long = NO_STREAM_GRACE_MS) {
    private var graceUntilMs = Long.MIN_VALUE
    private var wasArmed = false

    /** The error to record (and stop collection) now, or null to do nothing. */
    fun decide(reason: CellsError?, config: CellsConfig, windowOpen: Boolean, nowMs: Long): CellsError? {
        val armed = config.collect && !windowOpen // background collection only; an open window is never cut
        if (armed && !wasArmed) graceUntilMs = nowMs + graceMs
        wasArmed = armed
        if (reason == null || config.error == reason || !armed) return null
        if (reason == CellsError.NOT_FOUND && nowMs < graceUntilMs) return null
        return reason
    }

    companion object {
        /** No cell frames for this long of background collection → the car has no stream here; stop and tell the
         *  driver. Generous (5 min) so a slow-starting stream is not cut short; the window-open case is never cut. */
        const val NO_STREAM_GRACE_MS = 300_000L
    }
}

/** Whole days since the last 100 %; null when unknown or when the wall clock went back more than a day. */
internal fun daysSinceFull(wallMs: Long, lastFullMs: Long): Int? {
    if (lastFullMs <= 0L || wallMs < lastFullMs - DAY_MS) return null
    return ((wallMs - lastFullMs) / DAY_MS).toInt().coerceAtLeast(0)
}

/** SOC 100 marks the last full charge; written at most once a minute while it stays at 100. */
internal fun CellsSettings.noteFull(s: LiveSample) {
    if (s.soc != FULL_SOC) return
    val last = lastFull100WallMs
    if (s.wallMs < last || s.wallMs - last >= FULL_WRITE_GAP_MS) lastFull100WallMs = s.wallMs
}

/** The manual snapshot counts as a rest measurement only at rest current and not charging. */
internal fun restConditions(s: LiveSample): Boolean =
    s.currentA?.let { abs(it) <= CellSchedule.REST_A } == true && !s.charging

/** What was wrong when the driver took the snapshot; empty = good conditions. Unknown current is not «at rest». */
internal fun manualProblems(s: LiveSample, restMin: Int?, probeMinC: Int?): List<ManualProblem> = buildList {
    if (s.currentA?.let { abs(it) <= CellSchedule.REST_A } != true) add(ManualProblem.CURRENT)
    when {
        restMin == null -> add(ManualProblem.UNKNOWN_REST)
        restMin < REST_FULL_MIN -> add(ManualProblem.SHORT_REST)
    }
    if (s.charging) add(ManualProblem.CHARGING)
    if (probeMinC != null && probeMinC < COLD_C) add(ManualProblem.COLD)
}

/** The schedule's side of one stored row. */
internal data class RowConditions(
    val measure: MeasureKind?,
    val restMin: Int?,
    val restPeriod: Long?,
    val relax: Relax,
    val daysSinceFull: Int?,
    val flags: BmsFlags?,
)

/** One complete reading with its passport (the car state of [s] and the conditions [c]). */
internal fun snapshotRow(profile: CarProfile, s: LiveSample, r: CellReading.Complete, c: RowConditions): CellSnapshotEntity {
    val vmin = r.cellsMv.min()
    val vmax = r.cellsMv.max()
    return CellSnapshotEntity(
        ts = s.wallMs, elapsedMs = s.elapsedMs, profile = profile.id, measure = c.measure?.name,
        restPeriod = c.restPeriod, relax = c.relax.name, relaxDropMv = null,
        soc = s.soc, currentA = s.currentA, packV = s.packV, charging = s.charging,
        restMin = c.restMin, daysSinceFull = c.daysSinceFull,
        vminMv = vmin, vmaxMv = vmax, spreadMv = vmax - vmin,
        probeMinC = r.probesC.minOrNull(), probeMaxC = r.probesC.maxOrNull(),
        flagConsistency = c.flags?.consistency, flagTempDiff = c.flags?.tempDiff, flagUnbalanced = c.flags?.unbalanced,
        cells = CellBlob.encodeCells(r.cellsMv), probes = CellBlob.encodeProbes(r.probesC),
    )
}

/** The flags of the passport; a failed read only leaves them empty. */
internal suspend fun readFlags(flags: suspend () -> BmsFlags?): BmsFlags? {
    var out: BmsFlags? = null
    cellsStep("flags") { out = flags() }
    return out
}

/** One collector step: any failure is logged and the next step retries; only cancellation passes. */
@Suppress("TooGenericExceptionCaught") // why: the battery check must never crash the app; a failed step is logged, the next sample retries
internal inline fun cellsStep(op: String, block: () -> Unit) {
    try {
        block()
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        runCatching { Log.w(TAG, "cells $op failed: ${e.javaClass.simpleName}: ${e.message}") }
    }
}
