package com.bydmate.app.fork.alerts.watch

import android.content.Context
import android.util.Log
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps the alert center hot while the always-on TrackingService runs: while «следить в фоне» is on
 * it collects `AlertCenter.active` and hands newly poppable alerts to [AlertPopup]; off, it stops
 * collecting so the center can go cold. Started and stopped by the service. Never throws into it.
 * fork-local.
 */
@Suppress("TooGenericExceptionCaught") // runs on its own scope, which has no exception handler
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
            val s = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            scope = s
            s.launch {
                try {
                    val center = entry.alertCenter()
                    val settings = entry.alertSettings()
                    val picker = PopupPicker()
                    settings.config.map { it.background }.distinctUntilChanged().collectLatest { on ->
                        if (!on) return@collectLatest
                        // The level is combined in, so changing it takes effect without a new alert.
                        val levels = settings.config.map { it.popupLevel }.distinctUntilChanged()
                        combine(center.active, levels) { active, level -> active to level }.collect { (active, level) ->
                            try {
                                val batch = picker.pick(active, level) ?: return@collect
                                // Not shown (no permission, no window): give the alerts back so they can pop later.
                                if (!AlertPopup.show(app, batch)) picker.unmark(batch)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.w(TAG, "popup failed", e)
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "watch stopped", e)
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
