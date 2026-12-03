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
 * its scope only logs failures, and a loop that ends with an error clears itself so the next
 * [start] runs it again. fork-local.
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
                try {
                    watchAlerts(entry.alertCenter().active, entry.alertSettings().config) { AlertPopup.show(app, it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "watch stopped, the next start() runs it again", e)
                    synchronized(lock) { if (scope === s) scope = null }
                    s.cancel()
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

private const val WATCH_TAG = "AlertWatcher"
