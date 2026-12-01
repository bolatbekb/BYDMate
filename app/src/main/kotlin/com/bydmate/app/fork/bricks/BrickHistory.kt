package com.bydmate.app.fork.bricks

import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.app.ui.home.HOME_SAMPLE_MS
import com.bydmate.app.ui.home.common.throttleLatest
import com.bydmate.bricks.HistoryBuffer
import com.bydmate.bricks.MetricValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * fork (bricks): once per second writes the live metrics that graph bricks show into [buffer].
 * Graphable metrics all come from live data, so the other inputs are empty. Lives as long as the process.
 */
object BrickHistory {
    val buffer = HistoryBuffer()

    @Volatile private var keys: Set<String> = emptySet()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    fun track(keys: Set<String>) {
        this.keys = keys
        buffer.retain(keys)
        if (keys.isEmpty()) return
        synchronized(this) {
            if (job != null) return
            job = scope.launch {
                TrackingService.lastData.throttleLatest(HOME_SAMPLE_MS).collect { live ->
                    val now = System.currentTimeMillis()
                    val inputs = BrickInputs(DashboardUiState(), live, null, null, null, now)
                    for (key in this@BrickHistory.keys) {
                        val v = runCatching { (MetricSources.read(key, inputs) as? MetricValue.Num)?.v }.getOrNull()
                        buffer.add(key, now, v)
                    }
                }
            }
        }
    }
}
