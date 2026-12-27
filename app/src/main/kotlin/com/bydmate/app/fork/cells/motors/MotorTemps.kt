package com.bydmate.app.fork.cells.motors

import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.data.vehicle.BatchReadItem
import com.bydmate.app.data.vehicle.HelperClient
import com.bydmate.app.ui.tech.TechPanelUiState
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

private const val TX_GET_INT = 5
private const val DEV_GB = 1039
private const val MIN_C = -39
private const val MAX_C = 150
private const val RPM_NOISE_FLOOR = 10

/**
 * Motor and inverter °C of the Leopard 5, frame 0x4DA, confirmed by the owner's drive log (2026-11-23): 18–45 °C,
 * rising under load. The author's fids (frames 0x44D/0x44E, taken from the Leopard 3) read −40 or 182–209 on this car.
 * getInt only, never a write. Order: front inverter, front motor, rear inverter, rear motor.
 */
internal val MOTOR_TEMP_ITEMS = listOf(
    BatchReadItem(TX_GET_INT, DEV_GB, 1302331648), // Gb.GB_FRONT_MOTOR_IPM_TEMP_DM40 0x4DA00100
    BatchReadItem(TX_GET_INT, DEV_GB, 1302331672), // Gb.GB_FRONT_MOTOR_TEMP_DM40 0x4DA00118
    BatchReadItem(TX_GET_INT, DEV_GB, 1302331748), // Gb.GB_REAR_MOTOR_IPM_TEMP_DM40 0x4DA00164
    BatchReadItem(TX_GET_INT, DEV_GB, 1302331756), // Gb.GB_TREAR_MOTOR_TEMP_DM40 0x4DA0016C
)

data class MotorTemps(
    val inverterFront: Int?,
    val motorFront: Int?,
    val inverterRear: Int?,
    val motorRear: Int?,
) {
    companion object {
        /** Nothing read: every value a dash. */
        val NONE = MotorTemps(null, null, null, null)
    }
}

/** −39..150 is a temperature; −40 (no data), 65535 and everything else is none. */
internal fun motorTempOrNull(raw: Int): Int? = if (raw in MIN_C..MAX_C) raw else null

/**
 * The one rule for motor and inverter °C, whatever the theme ([MotorTempsSource] feeds them all). By default the values
 * come from [live] (the author's fids, catalog-remapped in the main poll). When [MotorFrameChoice] picked the 0x4DA
 * frame ([dm40Available], [MOTOR_TEMP_ITEMS]: a Leopard 5 / 8 whose author values fail) they come from [dm40] and never
 * from [live]: the author's fids read −40 or 182–209 there, so a failed 0x4DA read is dashes, not those numbers.
 * An axle [com.bydmate.app.data.nativestack.MotorPresence] judged absent (#426) is dashes on either source
 * (single-motor cars). Every value passes [motorTempOrNull].
 */
internal fun motorTempsFor(
    dm40Available: Boolean,
    live: DiParsData?,
    dm40: MotorTemps?,
    frontAbsent: Boolean = false,
    rearAbsent: Boolean = false,
): MotorTemps {
    fun t(v: Int?): Int? = v?.let(::motorTempOrNull)
    val base = if (dm40Available) {
        val r = dm40 ?: return MotorTemps.NONE
        MotorTemps(t(r.inverterFront), t(r.motorFront), t(r.inverterRear), t(r.motorRear))
    } else {
        val l = live ?: return MotorTemps.NONE
        MotorTemps(t(l.inverterTempFront), t(l.motorTempFront), t(l.inverterTempRear), t(l.motorTempRear))
    }
    return MotorTemps(
        inverterFront = base.inverterFront.takeUnless { frontAbsent },
        motorFront = base.motorFront.takeUnless { frontAbsent },
        inverterRear = base.inverterRear.takeUnless { rearAbsent },
        motorRear = base.motorRear.takeUnless { rearAbsent },
    )
}

/**
 * At rest the electric-motor rpm signal dithers (±1 in the drive log), which [abs] would show as a
 * 0↔1 flicker on the card; below [RPM_NOISE_FLOOR] there is no real rotation, so show 0. Magnitude otherwise.
 */
internal fun denoiseMotorRpm(rpm: Int?): Int? = rpm?.let { if (abs(it) < RPM_NOISE_FLOOR) 0 else abs(it) }

interface MotorTempsReader {
    /** Null = the read failed as a whole; a single bad value is a null field. */
    suspend fun read(): MotorTemps?
}

class HelperMotorTempsReader(private val helper: HelperClient) : MotorTempsReader {
    override suspend fun read(): MotorTemps? {
        val reply = helper.readBatch(MOTOR_TEMP_ITEMS) ?: return null
        if (reply.size != MOTOR_TEMP_ITEMS.size) return null
        val v = reply.map { (status, value) -> if (status == 0) motorTempOrNull(value) else null }
        return MotorTemps(inverterFront = v[0], motorFront = v[1], inverterRear = v[2], motorRear = v[3])
    }
}

/** Demo: the demo car's own temperatures; never touches the helper. */
class DemoMotorTempsReader(private val live: StateFlow<DiParsData?>) : MotorTempsReader {
    override suspend fun read(): MotorTemps? = live.value?.let {
        MotorTemps(it.inverterTempFront, it.motorTempFront, it.inverterTempRear, it.motorTempRear)
    }
}

/**
 * The «Моторы» card: the temperatures always from [temps] (the one source, a dash while unread). When the _DM40
 * frame resolved every rpm is a magnitude, with the electric motors denoised so the at-rest dither (±1) reads 0 ([denoiseMotorRpm]):
 * there the front motor turns negative forward and the rear negative in reverse (drive log 2026-11-23); the sign
 * says nothing to the driver (owner, 2026-11-23). Other cars keep their rpm as the author shows it.
 */
internal fun applyMotorsCard(state: TechPanelUiState, temps: MotorTemps?, dm40Resolved: Boolean): TechPanelUiState {
    val withTemps = state.copy(
        inverterTempFront = temps?.inverterFront,
        motorTempFront = temps?.motorFront,
        inverterTempRear = temps?.inverterRear,
        motorTempRear = temps?.motorRear,
    )
    if (!dm40Resolved) return withTemps
    return withTemps.copy(
        motorRpmFront = denoiseMotorRpm(state.motorRpmFront),
        motorRpmRear = denoiseMotorRpm(state.motorRpmRear),
        engineRpm = state.engineRpm?.let(::abs),
    )
}
