package com.bydmate.app.fork.cells.verdict

import android.util.Log
import com.bydmate.app.fork.cells.data.CellRepository
import com.bydmate.app.fork.cells.data.MeasureKey
import com.bydmate.app.fork.cells.ui.BatteryCheckData
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * The evaluation of the latest battery-check measurement, shared by the «Машина» row and the cell
 * alert source: the latest rest measurement, else the newest of any kind, re-read when that one or
 * its relax state changes; null while there are none. Works on any car — there is no model gate (the
 * model selector is gone). A failing read gives no evaluation, never an exception. fork-local.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LatestCellVerdict(
    repo: CellRepository,
    loader: CellHistoryLoader,
    scope: CoroutineScope,
    io: () -> CoroutineDispatcher,
) {
    private val data = BatteryCheckData(repo, loader)

    val evaluation: StateFlow<Evaluation?> = run {
        val newest = repo.measurements(1).map { list -> list.firstOrNull()?.let { MeasureKey(it.id, it.relax) } }
        combine(repo.latestRestKey(), newest) { rest, any -> rest ?: any }.distinctUntilChanged()
            .mapLatest { key -> key?.let { withContext(io()) { data.evaluate(it.id) } } }
    }.catch { t ->
        runCatching { Log.w("BatteryCheck", "battery check row failed: ${t.javaClass.simpleName}") }
        emit(null)
    }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_MS), null)

    private companion object {
        const val STOP_MS = 5_000L
    }
}
