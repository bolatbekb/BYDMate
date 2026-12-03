package com.bydmate.app.fork.alerts.watch

import android.content.Context
import android.util.Log
import com.bydmate.app.fork.alerts.model.Severity
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
                        // A level change only matters on the next emission, so read it fresh each time.
                        center.active.collect { active ->
                            try {
                                val level: Severity = settings.config.value.popupLevel
                                picker.pick(active, level)?.let { AlertPopup.show(app, it) }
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
