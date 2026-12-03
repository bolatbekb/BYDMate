package com.bydmate.app.fork.alerts.center

import android.util.Log
import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.AlertEvent
import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.source.AlertSource
import com.bydmate.app.fork.alerts.source.Readiness
import com.bydmate.app.fork.retryBackoffMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive

/** What the center tells the tile: not known yet, nothing to judge by (no live data), or the list. */ // fork: center status
sealed interface AlertsStatus {
    object Loading : AlertsStatus
    object NoData : AlertsStatus
    data class Ok(val alerts: List<Alert>) : AlertsStatus
}

/**
 * The one place alerts come together. It merges every source, applies the settings filter
 * (on/off + minimum level per source), sorts for the list and keeps a short in-memory history of
 * the events it saw. No persistent store this stage.
 *
 * [active] is cold until the list is open ([SharingStarted.WhileSubscribed]): with nothing watching,
 * the sources and their polling do not run — important on the head unit (low CPU, the owner's rule).
 * The history therefore collects only while the list is open; a service that watches all the time is
 * the next stage (the status-bar badge).
 */
class AlertCenter(
    sources: Set<AlertSource>,
    private val settings: AlertSettings,
    scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
    private val historyLimit: Int = HISTORY_LIMIT,
    fresh: Flow<Boolean> = flowOf(true), // fork: live-data freshness for the status
) {
    private val merged: Flow<List<Alert>> =
        if (sources.isEmpty()) {
            flowOf(emptyList())
        } else {
            // fork: a failing source reads as no alerts and is retried with a backoff, never kills the merged flow
            combine(
                sources.map { s ->
                    s.alerts().retryWhen { cause, attempt ->
                        if (!currentCoroutineContext().isActive) return@retryWhen false // real cancellation; an upstream timeout is retried
                        val wait = retryBackoffMs(attempt)
                        logFailure("alerts of ${s.id} (retry in ${wait / MS_PER_S} s)", cause)
                        emit(emptyList())
                        delay(wait)
                        true
                    }
                },
            ) { lists -> lists.toList().flatten() }
        }

    /** Each source's readiness by id (every source present); settings shows a caption when not Working. */ // fork: source readiness
    val readiness: Flow<Map<AlertSourceId, Readiness>> =
        if (sources.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(sources.map { s -> retriedReadiness(s).map { s.id to it } }) { pairs -> pairs.toMap() }
        }

    private val historyState = MutableStateFlow<List<AlertEvent>>(emptyList())

    /** The latest events first; newest active alerts that were not active before are appended. */
    val history: StateFlow<List<AlertEvent>> = historyState.asStateFlow()

    private var lastActiveKeys: Set<String> = emptySet()

    /** The active alerts the list shows: filtered by settings, sorted most-important first. */
    // fork: one shared filtered list feeds both active and status, so history is recorded once
    private val filtered: Flow<List<Alert>> = combine(merged, settings.config) { alerts, _ -> filterAndSort(alerts) }
        .onEach { recordHistory(it) }
        // fork: stops with its last subscriber and forgets its list, so a resubscribe never replays an old one;
        // active/status hold their own 5 s grace
        .shareIn(scope, SharingStarted.WhileSubscribed(0, replayExpirationMillis = 0), replay = 1)

    val active: StateFlow<List<Alert>> = filtered
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** Loading until the first filtered list; then Ok(list), or NoData when empty and the live data is stale. */ // fork: center status
    val status: StateFlow<AlertsStatus> = combine(filtered, fresh) { list, isFresh ->
        if (list.isEmpty() && !isFresh) AlertsStatus.NoData else AlertsStatus.Ok(list)
    }.stateIn( // fork: no stale status after a resubscribe — back to Loading until the first fresh list
        scope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS, replayExpirationMillis = 0),
        AlertsStatus.Loading,
    )

    private fun filterAndSort(alerts: List<Alert>): List<Alert> = alerts
        .filter(settings::passes)
        .sortedWith(
            compareByDescending<Alert> { it.severity.ordinal }
                .thenBy { it.block.ordinal }
                .thenBy { it.firstSeenMs }
                .thenBy { it.key },
        )

    private fun recordHistory(active: List<Alert>) {
        val keys = active.map { it.key }.toSet()
        val fresh = active.filter { it.key !in lastActiveKeys }
        lastActiveKeys = keys
        if (fresh.isEmpty()) return
        val at = now()
        val events = fresh.map { AlertEvent(it.sourceId, it.itemKey, it.severity, at) }
        historyState.value = (events + historyState.value).take(historyLimit)
    }

    /**
     * A source's readiness that survives its failures: on an error it keeps the last state it had
     * (Working before the first) and subscribes again after the backoff. fork: source readiness
     */
    private fun retriedReadiness(s: AlertSource): Flow<Readiness> = flow {
        var last: Readiness = Readiness.Working
        emitAll(
            s.readiness.onEach { last = it }.retryWhen { cause, attempt ->
                if (!currentCoroutineContext().isActive) return@retryWhen false // real cancellation; an upstream timeout is retried
                val wait = retryBackoffMs(attempt)
                logFailure("readiness of ${s.id} (retry in ${wait / MS_PER_S} s)", cause)
                emit(last)
                delay(wait)
                true
            },
        )
    }

    private fun logFailure(what: String, t: Throwable) {
        runCatching { Log.w(TAG, "$what failed, degraded: ${t.javaClass.simpleName}", t) }
    }

    companion object {
        private const val TAG = "AlertCenter"
        private const val MS_PER_S = 1_000L
        private const val HISTORY_LIMIT = 50
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
