package com.bydmate.app.fork.tank

import android.util.Log
import com.bydmate.app.fork.ledger.data.LedgerRepository
import com.bydmate.app.fork.ledger.data.TripTankDao
import com.bydmate.bricks.TankCurve
import com.bydmate.bricks.TankFit
import com.bydmate.bricks.TankObs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The app's one fuel tank curve (litres by tank %), fitted from petrol trips and confirmed refuels.
 *
 * [curve] is null without a tank volume and while a new volume is settling; otherwise the fit of the
 * observations after the last reset (linear when there are none). It is refitted on [Dispatchers.Default]
 * only when the observations or the volume really change: a refuel draft's % ticking or an unrelated
 * settings write yields the same inputs and is dropped before the fit.
 *
 * A reset is «Сбросить» ([reset]) or a new tank volume. The volume is saved on every keystroke in
 * «Мой автомобиль», so a change counts only once it has settled for [settleMs] and differs from the volume
 * the observations belong to (60 → 6 → 60 is no change). The first volume ever set keeps the data
 * gathered so far: trip and receipt litres do not depend on it.
 */
@OptIn(FlowPreview::class)
@Singleton
class TankCurveSource internal constructor(
    repo: LedgerRepository,
    private val store: TankCurveStore,
    trips: TripTankDao,
    scope: CoroutineScope,
    private val clock: () -> Long,
    private val settleMs: Long = SETTLE_MS,
) {
    @Inject constructor(repo: LedgerRepository, store: TankCurveStore, trips: TripTankDao) :
        this(repo, store, trips, CoroutineScope(SupervisorJob() + Dispatchers.Default), System::currentTimeMillis)

    private data class Inputs(val obs: List<TankObs>, val tankL: Double?)

    val curve: StateFlow<TankCurve?> = combine(
        trips.all(),
        repo.refuels.observeAll(),
        store.settings(),
    ) { t, r, s ->
        // a volume that is not yet the curve's one is settling (or about to reset the curve): no curve meanwhile
        val settled = s.tankL?.takeIf { s.volumeL == null || it == s.volumeL }
        // the plausibility filter reads litres against the tank: no settled volume, no observations (and no fit)
        Inputs(settled?.let { tankObservations(t, r, s.resetMs, it) }.orEmpty(), settled)
    }
        .distinctUntilChanged()
        .map { (obs, tankL) -> tankL?.let { TankFit.fit(obs, it) } }
        .flowOn(Dispatchers.Default)
        .retryOnFailure("curve")
        .stateIn(scope, SharingStarted.Eagerly, null)

    init {
        scope.launch {
            store.settings().map { it.tankL }.distinctUntilChanged().filterNotNull().debounce(settleMs)
                .map { onVolumeSettled(it) }
                .retryOnFailure("volume")
                .collect {}
        }
    }

    /** «Сбросить»: the curve starts over from now. */
    suspend fun reset() = store.setResetMs(clock())

    private suspend fun onVolumeSettled(tankL: Double) {
        val builtFor = store.volumeL()
        when {
            builtFor == null -> store.setVolumeL(tankL)
            builtFor != tankL -> store.restart(tankL, clock())
        }
    }

    /** A ledger DB failure (e.g. the file swapped by a restore) is logged and the flow resubscribes. */
    private fun <T> Flow<T>.retryOnFailure(what: String): Flow<T> = retryWhen { e, _ ->
        Log.w(TAG, "tank curve $what failed: ${e.message}", e)
        delay(RETRY_MS)
        true
    }

    private companion object {
        const val TAG = "TankCurveSource"
        const val SETTLE_MS = 5_000L
        const val RETRY_MS = 5_000L
    }
}
