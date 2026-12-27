package com.bydmate.app.fork.cells.motors

import android.util.Log
import com.bydmate.app.data.remote.DiParsData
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

private const val POLL_MS = 3_000L
private const val STOP_TIMEOUT_MS = 5_000L
private const val TAG = "MotorTempsSource"

/**
 * fork: the single exit point for motor and inverter °C, for every theme (Tech panel, Layers, the bricks). By default it
 * maps [live] (the author's fids). Only when [MotorFrameChoice] picked the 0x4DA frame ([dm40Available]: a Leopard 5 / 8
 * whose author values fail) it polls [reader] every [pollMs], only while someone collects [temps]. The rule itself is
 * [motorTempsFor].
 * [frontAbsent] / [rearAbsent]: the #426 verdict of [com.bydmate.app.data.nativestack.MotorPresence], dashing an
 * absent axle on either source. One per process (MotorTempsModule), shared by all collectors.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList") // the frame choice, the two inputs, the #426 verdict and the plumbing
class MotorTempsSource(
    dm40Available: Flow<Boolean>,
    live: Flow<DiParsData?>,
    private val reader: MotorTempsReader,
    private val frontAbsent: () -> Boolean,
    private val rearAbsent: () -> Boolean,
    scope: CoroutineScope,
    private val pollMs: Long = POLL_MS,
) {
    /** Dashes ([MotorTemps.NONE]) until the first value. */
    val temps: StateFlow<MotorTemps> = dm40Available.distinctUntilChanged()
        .flatMapLatest { on ->
            if (on) {
                // dashes until the first reply, never the previous source's values
                poll().onStart { emit(null) }.map { motorTempsFor(true, null, it, frontAbsent(), rearAbsent()) }
            } else {
                live.map { motorTempsFor(false, it, null, frontAbsent(), rearAbsent()) }
            }
        }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS, replayExpirationMillis = 0), MotorTemps.NONE)

    /** A failed or throwing read is null (dashes), never a crash. */
    private fun poll(): Flow<MotorTemps?> = flow {
        while (true) {
            emit(
                try {
                    reader.read()
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { // a failed read is «—»
                    Log.w(TAG, "motor temps read failed", e)
                    null
                },
            )
            delay(pollMs)
        }
    }
}
