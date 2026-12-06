package com.bydmate.app.fork.cells.coolant

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MS = 5_000L
private const val TAG = "CoolantTemps"

/**
 * The one coolant poll of the process, shared by the coolant tile and the alert source. Polls only while someone
 * collects [tempC] and [visibleFlow] is true — visibility now comes from the frontier resolver (COOLANT_C accepted),
 * not from a manual car model, so the demo passes a constant-true flow. A failed read is null, never a crash.
 * fork-local.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CoolantTemps(
    private val reader: CoolantReader,
    visibleFlow: Flow<Boolean>,
    scope: CoroutineScope,
    private val pollMs: Long = 5_000L,
) {
    val visible: StateFlow<Boolean> = visibleFlow
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, false)

    val tempC: StateFlow<Int?> = visible
        .flatMapLatest { shown -> if (shown) poll() else flowOf(null) }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private fun poll() = flow {
        while (true) {
            emit(readOrNull())
            delay(pollMs)
        }
    }

    /** A failed read is null; cancellation is never swallowed. */
    private suspend fun readOrNull(): Int? = try {
        reader.readC()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { // why: any reader failure reads as «—»
        runCatching { Log.w(TAG, "coolant read failed: ${e.javaClass.simpleName}") }
        null
    }
}
