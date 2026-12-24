package com.bydmate.app.fork.bricks

import android.content.Context
import com.bydmate.app.data.headunit.CpuStatSnapshot
import com.bydmate.app.data.headunit.HeadUnitMonitorRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** The head unit's CPU load and used RAM, in percent; null — not known (CPU needs the ADB helper). */
data class SystemLoadValue(val cpuPercent: Int?, val ramPercent: Int?)

/**
 * fork: the «CPU / RAM» status pill's source (owner 2026-12-20). Reads the author's head-unit monitor
 * ([HeadUnitMonitorRepository], no process list) every [PERIOD_MS] while collected — the pill on screen — and never
 * otherwise. The CPU share is the delta of two `/proc/stat` reads through the helper, so the first value is unknown.
 */
object SystemLoad {
    const val PERIOD_MS = 3_000L

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun headUnitMonitor(): HeadUnitMonitorRepository
    }

    fun flow(context: Context): Flow<SystemLoadValue> = flow {
        val repo = EntryPointAccessors.fromApplication(context.applicationContext, Deps::class.java).headUnitMonitor()
        var prev: CpuStatSnapshot? = null
        while (true) {
            val read = runCatching { repo.pollSnapshot(prevCpu = prev, includeTopProcs = false) }.getOrNull()
            if (read != null) {
                val (s, next) = read
                prev = next
                val ram = if (s.memTotalMb > 0) ((s.memUsedMb.toLong() * 100) / s.memTotalMb).toInt().coerceIn(0, 100) else null
                emit(SystemLoadValue(s.cpuPercent, ram))
            }
            delay(PERIOD_MS)
        }
    }
}
