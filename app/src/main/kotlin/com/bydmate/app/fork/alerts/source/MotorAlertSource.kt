package com.bydmate.app.fork.alerts.source

import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.model.AlertValue
import com.bydmate.app.fork.alerts.model.ScalarUnit
import com.bydmate.app.fork.cells.data.CarProfile
import com.bydmate.app.fork.cells.motors.MotorTemps
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan

/**
 * Motor and inverter temperatures, Leopard 5 only. On any other profile the temps flow is never
 * collected (the author's fids read garbage there), the source is silent and reports itself
 * unavailable. Each of the four items keeps its own hysteresis and first-seen time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MotorAlertSource(
    private val temps: Flow<MotorTemps>,
    private val profile: Flow<CarProfile>,
    private val now: () -> Long,
) : AlertSource {
    override val id = AlertSourceId.MOTOR_TEMP

    override val readiness: Flow<Readiness> = profile
        .map { if (it == CarProfile.LEOPARD5_318) Readiness.Working else Readiness.Unavailable(ReadinessHint.NOT_THIS_CAR) }
        .distinctUntilChanged()

    override fun alerts(): Flow<List<Alert>> = profile
        .distinctUntilChanged()
        .flatMapLatest { p ->
            if (p == CarProfile.LEOPARD5_318) {
                temps.scan(Step(emptyMap(), emptyList())) { step, t -> next(step, t) }.drop(1).map { it.alerts }
            } else {
                flowOf(emptyList())
            }
        }
        .distinctUntilChanged()

    private data class Step(val states: Map<String, ItemState>, val alerts: List<Alert>)

    private fun next(prev: Step, t: MotorTemps): Step {
        val readings = listOf(
            MOTOR_F to t.motorFront, MOTOR_R to t.motorRear, INV_F to t.inverterFront, INV_R to t.inverterRear,
        )
        val states = mutableMapOf<String, ItemState>()
        val alerts = mutableListOf<Alert>()
        readings.forEach { (key, reading) ->
            val value = reading?.toDouble()
            val spec = if (key == MOTOR_F || key == MOTOR_R) MOTOR_SPEC else INVERTER_SPEC
            val state = advance(prev.states[key], value, spec, now)
            if (state != null && value != null) {
                states[key] = state
                alerts += Alert(
                    id, itemKey = key, state.severity, state.firstSeenMs,
                    AlertValue.Scalar(value, ScalarUnit.CELSIUS, label = key),
                )
            }
        }
        return Step(states, alerts)
    }

    companion object {
        const val MOTOR_F = "motorF"
        const val MOTOR_R = "motorR"
        const val INV_F = "invF"
        const val INV_R = "invR"
        private val MOTOR_SPEC = ThresholdSpec(Direction.HIGH, warn = 120.0, crit = 140.0, clearMargin = 5.0)
        private val INVERTER_SPEC = ThresholdSpec(Direction.HIGH, warn = 85.0, crit = 100.0, clearMargin = 5.0)
    }
}
