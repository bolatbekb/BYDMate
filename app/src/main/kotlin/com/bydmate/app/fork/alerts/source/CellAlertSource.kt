package com.bydmate.app.fork.alerts.source

import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.model.AlertValue
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.cells.data.CarProfile
import com.bydmate.app.fork.cells.data.CellsConfig
import com.bydmate.app.fork.cells.verdict.Evaluation
import com.bydmate.app.fork.cells.verdict.Level
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan

/**
 * Cell imbalance, taken from the verdict of the «Проверка батареи» (the same one its «Машина» row
 * shows): watch is a warning, service is critical, anything else is no alert. Without a car or with
 * collection off there is no verdict to read, so the source is silent and needs setup.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CellAlertSource(
    private val evaluation: Flow<Evaluation?>,
    private val config: Flow<CellsConfig>,
    private val now: () -> Long,
) : AlertSource {
    override val id = AlertSourceId.CELL_IMBALANCE

    private val active: Flow<Boolean> = config.map { it.profile != CarProfile.NONE && it.collect }.distinctUntilChanged()

    override val readiness: Flow<Readiness> = active
        .map { if (it) Readiness.Working else Readiness.NeedsSetup(ReadinessHint.ENABLE_CELL_COLLECTION) }
        .distinctUntilChanged()

    override fun alerts(): Flow<List<Alert>> = active
        .flatMapLatest { on ->
            if (on) {
                evaluation.scan<Evaluation?, Pair<ItemState?, List<Alert>>>(null to emptyList()) { (prev, _), e -> next(prev, e?.level) }
                    .drop(1)
                    .map { it.second }
            } else {
                flowOf(emptyList())
            }
        }
        .distinctUntilChanged()

    private fun next(prev: ItemState?, level: Level?): Pair<ItemState?, List<Alert>> {
        val severity = when (level) {
            Level.WATCH -> Severity.WARNING
            Level.SERVICE -> Severity.CRITICAL
            else -> return null to emptyList()
        }
        val state = ItemState(severity, prev?.firstSeenMs ?: now())
        return state to listOf(Alert(id, itemKey = "", severity, state.firstSeenMs, AlertValue.Verdict(level)))
    }
}
