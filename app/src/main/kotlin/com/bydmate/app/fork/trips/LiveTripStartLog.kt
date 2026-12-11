package com.bydmate.app.fork.trips

import java.time.ZoneId

// fork-local: the trip log's process-start lines, kept out of LiveTrip.

/** The process start (and the restored open trip) in the trip log; [LiveTrip] calls it once. */
internal fun logTripStart(startMs: Long, demo: Boolean, exit: ExitInfo?, boot0: BootInfo, state: LiveTripState) {
    TripLog.event(
        startMs, "process_start",
        listOf(
            "demo" to demo, "exitReason" to exit?.reasonCode, "exitDesc" to exit?.description?.replace(' ', '_'),
            "exitAt" to exit?.atMs?.let { TripLogFormat.clock(it, ZoneId.systemDefault()) }, "bootCount" to boot0.bootCount,
            "elapsedS" to boot0.elapsedMs / MS_PER_S, "uptimeS" to boot0.uptimeMs / MS_PER_S, "sleepS" to boot0.sleepMs / MS_PER_S,
            "lastElapsedS" to state.open?.elapsedAtLastMs?.div(MS_PER_S),
            "lastSleepS" to state.open?.sleepAtLastMs?.div(MS_PER_S), "closed" to (state.closed != null),
        ),
    )
    state.open?.let {
        TripLog.event(
            System.currentTimeMillis(), "restore",
            listOf("start" to it.startMs, "lastSeen" to it.lastSeenMs, "finished" to state.finished.size),
        )
    }
}

private const val MS_PER_S = 1000L
