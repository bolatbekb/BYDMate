package com.bydmate.app.fork.range

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * fork: один опрос недавнего расхода машины (recent AEC) на процесс, общий для прогноза запаса. Опрашивает
 * [reader] только пока кто-то подписан на [rate] (главная на экране); значения меняются медленно (окно 50 км),
 * поэтому интервал большой. Сбой чтения → [RecentConsumption.NONE], не краш.
 */
class RecentConsumptionSource(
    private val reader: RecentConsumptionReader,
    scope: CoroutineScope,
    private val pollMs: Long = 15_000L,
) {
    val rate: StateFlow<RecentConsumption> = flow {
        while (true) {
            emit(readOrNone())
            delay(pollMs)
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RecentConsumption.NONE)

    private suspend fun readOrNone(): RecentConsumption = try {
        reader.read()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { // любой сбой чтения → NONE, прогноз откатится на learned
        runCatching { Log.w(TAG, "recent consumption read failed: ${e.javaClass.simpleName}") }
        RecentConsumption.NONE
    }

    private companion object {
        const val TAG = "RecentConsumption"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
