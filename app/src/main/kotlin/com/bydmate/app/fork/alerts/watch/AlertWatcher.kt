package com.bydmate.app.fork.alerts.watch

import android.content.Context
import android.util.Log
import com.bydmate.app.fork.alerts.center.AlertsConfig
import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.safeScope
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the alert center hot while the always-on TrackingService runs: while «следить в фоне» is on
 * it collects `AlertCenter.active` and hands newly poppable alerts to [AlertPopup]; off, it stops
 * collecting so the center can go cold. Started and stopped by the service. Never throws into it:
 * its scope only logs failures, and a loop that ends with an error is restarted in-process with a
 * backoff ([superviseWatch]). fork-local.
 */
@Suppress("TooGenericExceptionCaught") // why: any failure here must be logged, never reach the service
object AlertWatcher {
    private const val TAG = "AlertWatcher"
    private val lock = Any()
    private var scope: CoroutineScope? = null

    fun start(context: Context) {
        synchronized(lock) {
            if (scope != null) return
            val app = context.applicationContext
            val entry = try {
                EntryPointAccessors.fromApplication(app, AlertWatcherEntryPoint::class.java)
            } catch (e: Exception) {
                Log.w(TAG, "entry point unavailable, watcher not started", e)
                return
            }
            val s = safeScope(TAG)
            scope = s
            s.launch {
                // A failed loop restarts here with a backoff; stop() cancels the scope and with it the retries.
                superviseWatch(now = System::currentTimeMillis) {
                    watchAlerts(entry.alertCenter().active, entry.alertSettings().config) { AlertPopup.show(app, it) }
                }
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            scope?.cancel()
            scope = null
        }
    }
}

/**
 * The watcher's loop: while [config] says background, pops every new alert of [active] at the chosen
 * level through [show]. A failing [active] or [show] is logged and degrades (no popup); [active] is
 * subscribed again the next time background turns on. fork-local.
 */
@Suppress("TooGenericExceptionCaught") // why: a failed popup must not end the watch
internal suspend fun watchAlerts(
    active: Flow<List<Alert>>,
    config: Flow<AlertsConfig>,
    show: suspend (PopupBatch) -> Boolean,
) {
    val picker = PopupPicker()
    config.map { it.background }.distinctUntilChanged().collectLatest { on ->
        if (!on) return@collectLatest
        // The level is combined in, so changing it takes effect without a new alert.
        val levels = config.map { it.popupLevel }.distinctUntilChanged()
        val safeActive = active.catch { t -> runCatching { Log.w(WATCH_TAG, "active alerts failed, no popups", t) } }
        combine(safeActive, levels) { list, level -> list to level }.collect { (list, level) ->
            try {
                val batch = picker.pick(list, level) ?: return@collect
                // Not shown (no permission, no window): give the alerts back so they can pop later.
                if (!show(batch)) picker.unmark(batch)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { Log.w(WATCH_TAG, "popup failed", e) }
            }
        }
    }
}

/**
 * Runs [watch] and, when it fails (not cancellation), runs it again after a backoff: 5 s, 30 s, then
 * every 5 min. A run that lasted [healthyMs] (10 min) before failing counts as clean and resets the
 * backoff. Returns only when [watch] returns normally; cancellation passes through. fork-local.
 */
@Suppress("TooGenericExceptionCaught") // why: any failure of the loop is retried, never reaches the service
internal suspend fun superviseWatch(
    now: () -> Long,
    healthyMs: Long = HEALTHY_MS,
    watch: suspend () -> Unit,
) {
    var attempt = 0
    while (true) {
        val startedAt = now()
        try {
            watch()
            return
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (now() - startedAt >= healthyMs) attempt = 0
            val wait = RETRY_BACKOFF_MS[attempt.coerceAtMost(RETRY_BACKOFF_MS.lastIndex)]
            attempt++
            runCatching { Log.w(WATCH_TAG, "watch failed, retry #$attempt in ${wait / MS_PER_S} s", e) }
            delay(wait)
        }
    }
}

private const val WATCH_TAG = "AlertWatcher"
private const val HEALTHY_MS = 10 * 60_000L
private const val MS_PER_S = 1_000L
private val RETRY_BACKOFF_MS = longArrayOf(5_000L, 30_000L, 5 * 60_000L)
