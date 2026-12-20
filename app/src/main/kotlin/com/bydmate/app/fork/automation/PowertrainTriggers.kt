package com.bydmate.app.fork.automation

import android.content.Context
import com.bydmate.app.R
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.fork.cells.coolant.CoolantTemps
import com.bydmate.app.fork.safeScope
import com.bydmate.app.fork.startup.VehicleKindSeed
import com.bydmate.app.ui.automation.TriggerParamOption
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * The automation's PHEV conditions, appended to the author's TRIGGER_PARAMS (one fork line):
 * «Режим EV/HEV» — equal / not equal to EV or HEV, the car's mode right now (like the gear condition: the author's
 * engine fires on the condition turning true, so «== HEV» fires when the engine starts working);
 * «Температура ОЖ» — engine coolant °C, only where the frontier resolver found the sensor. fork-local.
 */
object PowertrainTriggers {
    const val PARAM_MODE = "ForkEvHev"
    const val PARAM_COOLANT = "ForkCoolant"
    val PARAMS = setOf(PARAM_MODE, PARAM_COOLANT)

    const val MODE_EV = "1"
    const val MODE_HEV = "2"

    val TRIGGER_PARAMS = listOf(
        TriggerParamOption(
            PARAM_MODE, "EV/HEV模式", R.string.fork_auto_param_ev_hev, R.string.auto_cat_driving,
            enumValues = listOf(MODE_EV to R.string.fork_auto_enum_ev, MODE_HEV to R.string.fork_auto_enum_hev),
        ),
        TriggerParamOption(
            PARAM_COOLANT, "冷却液温度", R.string.fork_auto_param_coolant, R.string.auto_cat_temperature,
            R.string.auto_unit_celsius,
        ),
    )

    /** The engine's value of a fork PHEV condition, null = no data (the condition is false). */
    fun value(param: String, data: DiParsData): Double? = when (param) {
        PARAM_MODE -> modeCode(data.workMode)
        PARAM_COOLANT -> CoolantNow.value()
        else -> null
    }

    /** The car's work mode (0 stop, 1 EV, 2 forced EV, 3 HEV) as the condition's code: HEV only when the engine
     *  works, every other known mode is EV; no reading is no data. */
    internal fun modeCode(workMode: Int?): Double? = when (workMode) {
        null -> null
        WORK_MODE_HEV -> MODE_HEV.toDouble()
        else -> MODE_EV.toDouble()
    }

    /** The conditions the editor offers on this car: none of the PHEV ones on an electric car; coolant only where
     *  its sensor was found. An unknown car type shows the mode (the first run before the car answers). Grouped by
     *  category in the author's order, so the fork's conditions (appended at the end) join the author's groups
     *  instead of a second «Движение» / «Климат» at the bottom of the menu. */
    fun visible(all: List<TriggerParamOption>, kind: VehicleKind = VehicleKindSeed.initial(),
                coolantFound: Boolean = CoolantNow.found()): List<TriggerParamOption> =
        all.filter {
            when (it.param) {
                PARAM_MODE -> kind != VehicleKind.EV
                PARAM_COOLANT -> kind != VehicleKind.EV && coolantFound
                else -> true
            }
        }.groupBy { it.categoryRes }.values.flatten()

    private const val WORK_MODE_HEV = 3
}

/** The fork's automation conditions the author's engine asks for (one fork line in getParamValue). fork-local. */
object ForkConditions {
    val PARAMS: Set<String> =
        com.bydmate.app.fork.air.AirNow.PARAMS + PowertrainTriggers.PARAMS + ParkedFor.PARAM

    fun value(param: String, data: DiParsData): Double? = when {
        param in com.bydmate.app.fork.air.AirNow.PARAMS -> com.bydmate.app.fork.air.AirNow.value(param)
        param == ParkedFor.PARAM -> ParkedFor.value(data, System.currentTimeMillis())
        else -> PowertrainTriggers.value(param, data)
    }
}

/**
 * Coolant °C for the automation, read through the shared [CoolantTemps] poll only while a rule asks (the engine
 * evaluates every few seconds) plus [WANT_HOLD_MS] after the last ask; otherwise the poll stays off. fork-local.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object CoolantNow {
    private const val TAG = "CoolantNow"
    internal const val WANT_HOLD_MS = 120_000L
    private const val TICK_MS = 10_000L

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun coolantTemps(): CoolantTemps
    }

    @Volatile private var temps: CoolantTemps? = null
    @Volatile private var last: Int? = null
    @Volatile private var wantedAt = 0L
    private val wanted = MutableStateFlow(false)

    fun start(context: Context) {
        if (temps != null) return
        val t = runCatching {
            EntryPointAccessors.fromApplication(context.applicationContext, Deps::class.java).coolantTemps()
        }.getOrNull() ?: return
        temps = t
        val scope = safeScope(TAG)
        scope.launch {
            wanted.flatMapLatest { if (it) t.tempC else flowOf(null) }.collect { last = it }
        }
        scope.launch {
            while (true) {
                if (wanted.value && System.currentTimeMillis() - wantedAt > WANT_HOLD_MS) wanted.value = false
                delay(TICK_MS)
            }
        }
    }

    /** The latest coolant °C, or null; every call keeps the poll going. */
    fun value(): Double? {
        wantedAt = System.currentTimeMillis()
        if (!wanted.value) wanted.value = true
        return last?.toDouble()
    }

    /** True once the car's coolant sensor was found (demo: always). */
    fun found(): Boolean = temps?.visible?.value == true
}
