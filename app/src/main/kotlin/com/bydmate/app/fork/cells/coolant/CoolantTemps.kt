package com.bydmate.app.fork.cells.coolant

import android.util.Log
import com.bydmate.app.fork.cells.data.CarProfile
import com.bydmate.app.fork.cells.data.CellsSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MS = 5_000L
private const val TAG = "CoolantTemps"

/**
 * The one coolant poll of the process, shared by the coolant tile and the alert source. Polls only
 * while someone collects [tempC] and the car is a Leopard 5; a failed read is null, never a crash.
 * fork-local.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CoolantTemps(
    settings: CellsSettings,
    private val reader: CoolantReader,
    scope: CoroutineScope,
    private val pollMs: Long = 5_000L,
) {
    val visible: StateFlow<Boolean> = settings.config
        .map { it.profile == CarProfile.LEOPARD5_318 }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, settings.config.value.profile == CarProfile.LEOPARD5_318)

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
