package com.bydmate.app.fork.tank

import android.content.Context
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.fork.tank.ui.TripTankEntryPoint
import com.bydmate.app.fork.range.RangeTripRecord
import com.bydmate.app.fork.trips.LiveSession
import com.bydmate.app.fork.trips.TripEvent
import dagger.hilt.android.EntryPointAccessors

/** Which edge of a trip a tank % belongs to. */
enum class TankEdge { START, END }

/** One tank edge to write: the trip that [start]ed at that time, and which [edge]. */
data class TankEdgeWrite(val start: Long, val edge: TankEdge)

/**
 * The tank % at both edges of a trip, from the fork's own trip tracker (2026-12-11). It runs whatever feeds the
 * author's trips: on a car whose trips come from its EnergyData the author's recorder is passive, and the tank curve
 * got no trip at all. The rows are keyed by the tracker's trip start; the trip details find theirs by time. fork-local.
 */
object LiveTankEdges {

    /** The writes [events] call for: an open's start edge; a finish's end edge when [endFresh] says its reading is. */
    fun writes(events: List<TripEvent>, endFresh: (start: Long) -> Boolean): List<TankEdgeWrite> =
        events.mapNotNull { e ->
            val start = e.fields.firstOrNull { it.first == "start" }?.second as? Long ?: return@mapNotNull null
            when (e.name) {
                "open" -> TankEdgeWrite(start, TankEdge.START)
                "finish" -> TankEdgeWrite(start, TankEdge.END).takeIf { endFresh(start) }
                else -> null
            }
        }

    /**
     * The trip tracker's tick: the edges its [events] call for, written with this tick's [data]; a finish's end edge
     * only when the reading is the trip's last ([RangeTripRecord.endReadingFresh] against [was], the trip before the
     * tick), as the range end line takes it.
     */
    suspend fun onEvents(context: Context, events: List<TripEvent>, data: DiParsData?, dataAtMs: Long, was: LiveSession?) {
        val writes = writes(events) { start ->
            RangeTripRecord.endReadingFresh(dataAtMs, was?.takeIf { it.startMs == start }?.lastSeenMs)
        }
        apply(context, writes, data)
    }

    /** Writes [writes] with [data] through the app's recorder; any failure is the recorder's to log. */
    suspend fun apply(context: Context, writes: List<TankEdgeWrite>, data: DiParsData?) {
        if (writes.isEmpty() || data == null) return
        val recorder = EntryPointAccessors.fromApplication(context.applicationContext, TripTankEntryPoint::class.java)
            .tripTankRecorder()
        for (w in writes) {
            when (w.edge) {
                TankEdge.START -> recorder.onOpen(w.start, data)
                TankEdge.END -> recorder.onClose(w.start, data)
            }
        }
    }
}
