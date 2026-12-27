package com.bydmate.app.fork.cells.motors

import com.bydmate.app.data.car.CarPresetId
import com.bydmate.app.data.car.CarVisualCatalog
import com.bydmate.app.data.remote.DiParsData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn

/** The Leopard 5 and Leopard 8 — the only cars the 0x4DA frame ([MOTOR_TEMP_ITEMS]) is ever read on. */
internal fun isLeopardMotorFrameCar(autoType: Int?): Boolean =
    CarVisualCatalog.presetForAutoType(autoType).let { it == CarPresetId.LEOPARD_5 || it == CarPresetId.LEOPARD_8 }

/**
 * The author's four values do not work on this car: one of them (on an axle the car has) is not a temperature —
 * no value, −40, 182–209 and the like, as on the Leopard 5. No data yet ([live] null) is not a verdict.
 */
internal fun authorMotorTempsBroken(live: DiParsData?, frontAbsent: Boolean, rearAbsent: Boolean): Boolean {
    if (live == null) return false
    val front = if (frontAbsent) emptyList() else listOf(live.motorTempFront, live.inverterTempFront)
    val rear = if (rearAbsent) emptyList() else listOf(live.motorTempRear, live.inverterTempRear)
    return (front + rear).any { v -> v?.let(::motorTempOrNull) == null }
}

/**
 * fork: which source the motor and inverter °C come from. The author's fids first, on every car (they work on the
 * Han L, Leopard 3 and others). Our 0x4DA frame only as the fallback, and only on a Leopard 5 / 8 ([leopard]) whose
 * author values do not work ([authorMotorTempsBroken]); the choice then holds for the process, so a value that
 * flickers in and out of range never swaps the source back and forth. [dm40] true = read the 0x4DA frame.
 */
class MotorFrameChoice(
    leopard: Flow<Boolean>,
    live: Flow<DiParsData?>,
    frontAbsent: () -> Boolean,
    rearAbsent: () -> Boolean,
    scope: CoroutineScope,
) {
    val dm40: StateFlow<Boolean> = combine(leopard, live) { l, d -> l && authorMotorTempsBroken(d, frontAbsent(), rearAbsent()) }
        .scan(false) { latched, now -> latched || now }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, false)
}
