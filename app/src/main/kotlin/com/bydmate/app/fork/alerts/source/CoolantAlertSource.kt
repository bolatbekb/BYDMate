package com.bydmate.app.fork.alerts.source

import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.model.AlertValue
import com.bydmate.app.fork.alerts.model.ScalarUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan

/**
 * Engine coolant temperature, where the frontier resolver finds the signal (not every car has it). When it is
 * unsupported the temperature flow is never collected (so the shared poll stays off), the source is silent and
 * reports itself unavailable.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CoolantAlertSource(
    private val temp: Flow<Int?>,
    private val visible: Flow<Boolean>,
    private val now: () -> Long,
) : AlertSource {
    override val id = AlertSourceId.COOLANT_TEMP

    override val readiness: Flow<Readiness> = visible
        .map { if (it) Readiness.Working else Readiness.Unavailable(ReadinessHint.NOT_THIS_CAR) }
        .distinctUntilChanged()

    override fun alerts(): Flow<List<Alert>> = visible
        .distinctUntilChanged()
        .flatMapLatest { shown ->
            if (shown) {
                temp.scan<Int?, Pair<ItemState?, List<Alert>>>(null to emptyList()) { (prev, _), t -> next(prev, t) }
                    .drop(1)
                    .map { it.second }
            } else {
                flowOf(emptyList())
            }
        }
        .distinctUntilChanged()

    private fun next(prev: ItemState?, t: Int?): Pair<ItemState?, List<Alert>> {
        val value = t?.toDouble()
        val state = advance(prev, value, SPEC, now)
        if (state == null || value == null) return null to emptyList()
        return state to listOf(
            Alert(id, itemKey = "", state.severity, state.firstSeenMs, AlertValue.Scalar(value, ScalarUnit.CELSIUS)),
        )
    }

    private companion object {
        val SPEC = ThresholdSpec(Direction.HIGH, warn = 100.0, crit = 108.0, clearMargin = 3.0)
    }
}
