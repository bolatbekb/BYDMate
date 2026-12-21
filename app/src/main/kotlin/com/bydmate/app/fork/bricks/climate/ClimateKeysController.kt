package com.bydmate.app.fork.bricks.climate

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.bydmate.app.R
import com.bydmate.app.data.autoservice.SentinelDecoder
import com.bydmate.app.data.dtc.CarAutoType
import com.bydmate.app.data.automation.ActionDispatcher
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.data.vehicle.HelperClient
import com.bydmate.app.data.vehicle.WriteAllowlist
import com.bydmate.app.data.vehicle.steeringHeatLevels
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.fork.safeScope
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.automation.LevelFamily
import com.bydmate.app.util.appLocalizedContext
import com.bydmate.app.data.vehicle.RearSeat
import com.bydmate.bricks.CLIMATE_REAR_SEAT_LEVELS
import com.bydmate.bricks.CLIMATE_SEAT_LEVELS
import com.bydmate.bricks.ClimateKey
import com.bydmate.bricks.levelsOf
import com.bydmate.bricks.nextLevel
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What a key of «Климат: кнопки» shows: the [level] the car reported (null = unknown), the [levels] of its
 * circle (0 = not on this car, null = unknown) and whether a command is in flight ([busy]). fork-local.
 */
data class ClimateKeyState(val level: Int? = null, val levels: Int? = null, val busy: Boolean = false)

/**
 * The one thin adapter of «Климат: кнопки» over the author's car APIs. A tap reads the key's state the way
 * the author's automation «toggle» reads it, picks the next level ([nextLevel]) and sends the same absolute
 * level command an automation step sends, through [ActionDispatcher.dispatch]: no write path of its own.
 * Then it re-reads the car (the wheel for up to [POLL_BUDGET_MS], a seat for up to [SEAT_POLL_BUDGET_MS]) and
 * shows what the car reports, never the guess. While a tile is on screen ([startFollowing]) the seat keys
 * follow [TrackingService.lastData] on their own.
 * One command per key at a time; a tap on a busy key is dropped. Every failure is logged and degrades
 * the key to «—»; nothing is rethrown. In demo mode nothing is sent: the circle is simulated. fork-local.
 */
@Singleton
// TooGenericExceptionCaught: a failed read or write must degrade the key, never crash the app.
// TooManyFunctions: the read/cycle/set paths split into small helpers per key kind.
@Suppress("TooGenericExceptionCaught", "TooManyFunctions")
class ClimateKeysController @Inject constructor(
    private val dispatcher: ActionDispatcher,
    private val helper: HelperClient,
    @ApplicationContext private val context: Context,
) {
    private val scope = safeScope(TAG, Dispatchers.IO)
    private val inFlight: MutableSet<ClimateKey> = ConcurrentHashMap.newKeySet()
    private val demoLevels = ConcurrentHashMap<ClimateKey, Int>()
    @Volatile private var steeringCount: Int? = null
    @Volatile private var seatCount: Int? = null

    private val _state = MutableStateFlow(ClimateKey.entries.associateWith { ClimateKeyState() })
    val state: StateFlow<Map<ClimateKey, ClimateKeyState>> = _state

    /** Re-reads the steering level count and every key's level (tile shown, app resumed). */
    fun refresh() {
        scope.launch {
            if (isDemo(context)) {
                // the demo car takes the head unit's model: on a Leopard 8 its seats show three levels
                val seats = seatLevelsFor(carType())
                ClimateKey.entries.forEach { k ->
                    set(k) { it.copy(level = demoLevels[k] ?: 0, levels = levelsOf(k, DEMO_STEERING_LEVELS, seats)) }
                }
                return@launch
            }
            val type = carType()
            val count = steeringLevelsFor(type, guarded("count") { readSteeringCount(helper) })
            steeringCount = count
            val seats = seatLevelsFor(type)
            ClimateKey.entries.forEach { k ->
                if (k !in inFlight) {
                    val level = guarded("read $k") { readLevel(k, count) }
                    val levels = guarded("levels $k") { levelsFor(k, count) }
                    set(k) { it.copy(level = level, levels = levels) }
                }
            }
        }
    }

    /**
     * Follows [TrackingService.lastData] for the two seat keys while a tile is on screen: each new snapshot is
     * mapped to the seat levels the way the toggle reads them, and a changed level is shown unless that key
     * has a command in flight. Cancel the returned job when the tile leaves the screen. No-op in demo mode.
     */
    fun startFollowing(): Job = scope.launch {
        if (isDemo(context)) return@launch
        suspend fun follow(key: ClimateKey, read: suspend (DiParsData?) -> Int?) {
            TrackingService.lastData
                .map { snap -> guarded("follow $key") { read(snap) } }
                .distinctUntilChanged()
                .collect { level ->
                    if (key !in inFlight) set(key) { it.copy(level = level, levels = levelsOf(key, null, seatCount ?: CLIMATE_SEAT_LEVELS)) }
                }
        }
        launch { follow(ClimateKey.SEAT_HEAT_DRIVER) { dispatcher.seatHeatDriverState(it) } }
        launch { follow(ClimateKey.SEAT_VENT_DRIVER) { dispatcher.seatVentDriverState(it) } }
        launch { follow(ClimateKey.SEAT_HEAT_PASSENGER) { dispatcher.seatHeatPassengerState(it) } }
        launch { follow(ClimateKey.SEAT_VENT_PASSENGER) { dispatcher.seatVentPassengerState(it) } }
    }

    /** One tap on [key]: ignored while its previous command is in flight. */
    fun tap(key: ClimateKey) {
        if (!inFlight.add(key)) return
        set(key) { it.copy(busy = true) }
        scope.launch {
            try {
                if (isDemo(context)) demoTap(key) else carTap(key)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "tap $key failed, degraded: ${e.javaClass.simpleName}", e)
                set(key) { it.copy(level = null) }
            } finally {
                inFlight.remove(key)
                set(key) { it.copy(busy = false) }
            }
        }
    }

    /** Long-press level picker: set [key] straight to [level] (0 = off), ignored while a command is in flight. fork. */
    fun setLevel(key: ClimateKey, level: Int) {
        if (!inFlight.add(key)) return
        set(key) { it.copy(busy = true) }
        scope.launch {
            try {
                if (isDemo(context)) demoSet(key, level) else carSet(key, level)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "setLevel $key failed, degraded: ${e.javaClass.simpleName}", e)
                set(key) { it.copy(level = null) }
            } finally {
                inFlight.remove(key)
                set(key) { it.copy(busy = false) }
            }
        }
    }

    private suspend fun carTap(key: ClimateKey) {
        // one snapshot per tap: a concurrent refresh() must not switch a one-level wheel to level commands mid-tap
        val count = countFor(key)
        val levels = levelsFor(key, count)
        val current = readLevel(key, count)
        set(key) { it.copy(level = current, levels = levels) }
        val target = nextLevel(current, levels)
        if (target == null) {
            Log.i(TAG, "tap $key: level=$current levels=$levels -> nothing sent")
            return
        }
        send(key, target, count)
    }

    /** Set [key] to an exact [level] (the long-press level picker), clamped to the key's circle. fork. */
    private suspend fun carSet(key: ClimateKey, level: Int) {
        val count = countFor(key)
        val levels = levelsFor(key, count)
        val current = readLevel(key, count)
        set(key) { it.copy(level = current, levels = levels) }
        val target = level.coerceIn(0, levels ?: level)
        send(key, target, count)
    }

    /** The levels of [key]: a rear seat only when the car has it (equipped), else the pure count. */
    private suspend fun levelsFor(key: ClimateKey, count: Int?): Int? {
        val rear = rearSeatOf(key) ?: return levelsOf(key, count, seatCount ?: seatLevelsFor(carType()))
        return if (rear in dispatcher.rearSeatHeatSides()) CLIMATE_REAR_SEAT_LEVELS else 0
    }

    private fun rearSeatOf(key: ClimateKey): RearSeat? = when (key) {
        ClimateKey.SEAT_HEAT_REAR_LEFT -> RearSeat.LEFT
        ClimateKey.SEAT_HEAT_REAR_RIGHT -> RearSeat.RIGHT
        else -> null
    }

    private suspend fun countFor(key: ClimateKey): Int? =
        if (key == ClimateKey.STEERING_HEAT) {
            (steeringCount ?: steeringLevelsFor(carType(), readSteeringCount(helper))).also { steeringCount = it }
        } else {
            steeringCount
        }

    /** Sends the absolute-level command for [key] and re-reads what the car then reports. */
    private suspend fun send(key: ClimateKey, target: Int, count: Int?) {
        val action = climateAction(key, target, context, count)
        val result = dispatcher.dispatch(action, TrackingService.lastData.value)
        Log.i(TAG, "set $key -> '${action.command}' success=${result.success}")
        if (!result.success) {
            toast(context, result.reason)
            val reread = guarded("reread $key") { readLevel(key, count) }
            set(key) { it.copy(level = reread) }
            return
        }
        val seen = pollFor(key, target, count)
        Log.i(TAG, "set $key: wanted=$target car reports=$seen")
        set(key) { it.copy(level = seen) }
    }

    /**
     * Re-reads [key] until it reports [target] or its budget runs out; the last reading. A seat waits longer
     * ([SEAT_POLL_BUDGET_MS]): its level comes from the snapshot, which ticks about every 3 s.
     */
    private suspend fun pollFor(key: ClimateKey, target: Int, count: Int?): Int? {
        val budget = if (key == ClimateKey.STEERING_HEAT) POLL_BUDGET_MS else SEAT_POLL_BUDGET_MS
        var seen = guarded("poll $key") { readLevel(key, count) }
        var waited = 0L
        while (seen != target && waited < budget) {
            delay(POLL_STEP_MS)
            waited += POLL_STEP_MS
            seen = guarded("poll $key") { readLevel(key, count) }
        }
        return seen
    }

    private suspend fun demoTap(key: ClimateKey) {
        delay(DEMO_DELAY_MS)
        val levels = levelsOf(key, DEMO_STEERING_LEVELS, seatCount ?: CLIMATE_SEAT_LEVELS)
        val next = nextLevel(demoLevels[key] ?: 0, levels) ?: return
        demoLevels[key] = next
        set(key) { it.copy(level = next, levels = levels) }
    }

    private suspend fun demoSet(key: ClimateKey, level: Int) {
        delay(DEMO_DELAY_MS)
        val levels = levelsOf(key, DEMO_STEERING_LEVELS, seatCount ?: CLIMATE_SEAT_LEVELS)
        val target = level.coerceIn(0, levels ?: level)
        demoLevels[key] = target
        set(key) { it.copy(level = target, levels = levels) }
    }

    /** The key's level as the author's toggle reads it, for the wheel's level [count]; null = unknown. */
    private suspend fun readLevel(key: ClimateKey, count: Int?): Int? = when (key) {
        ClimateKey.SEAT_HEAT_DRIVER -> dispatcher.seatHeatDriverState(TrackingService.lastData.value)
        ClimateKey.SEAT_VENT_DRIVER -> dispatcher.seatVentDriverState(TrackingService.lastData.value)
        ClimateKey.SEAT_HEAT_PASSENGER -> dispatcher.seatHeatPassengerState(TrackingService.lastData.value)
        ClimateKey.SEAT_VENT_PASSENGER -> dispatcher.seatVentPassengerState(TrackingService.lastData.value)
        ClimateKey.SEAT_HEAT_REAR_LEFT -> dispatcher.rearSeatHeatLevel(RearSeat.LEFT)
        ClimateKey.SEAT_HEAT_REAR_RIGHT -> dispatcher.rearSeatHeatLevel(RearSeat.RIGHT)
        ClimateKey.STEERING_HEAT -> {
            val state = helper.read(WriteAllowlist.STEERING_HEAT_STATE_DEV, WriteAllowlist.STEERING_HEAT_STATE_FID)?.toInt()
            val levels = count
            // a one-level (on/off) wheel is read by its state only, never by the gear fid
            val gear = if (state == STEERING_STATE_ON && levels != 1) {
                helper.read(WriteAllowlist.STEERING_HEAT_STATE_DEV, WriteAllowlist.STEERING_HEAT_GEAR_FID)?.toInt()
            } else {
                null
            }
            steeringLevelOf(state, gear, levels)
        }
    }

    /** The car's model code (the author's reader keeps it for the process); it also fixes the seat level count. */
    private suspend fun carType(): Int? {
        val type = CarAutoType.detected.value ?: guarded("autotype") { CarAutoType.read(helper) }
        if (type != null) seatCount = seatLevelsFor(type)
        return type
    }

    private fun set(key: ClimateKey, f: (ClimateKeyState) -> ClimateKeyState) =
        _state.update { m -> m + (key to f(m[key] ?: ClimateKeyState())) }

    private companion object {
        const val STEERING_STATE_ON = 2
        const val POLL_BUDGET_MS = 3_000L
        const val SEAT_POLL_BUDGET_MS = 7_000L
        const val POLL_STEP_MS = 300L
        const val DEMO_DELAY_MS = 400L
        const val DEMO_STEERING_LEVELS = 3
    }
}

private const val TAG = "ClimateKeys"


/**
 * The config read the author's steering channel does (an unreadable config stays null, not 0); a readable
 * config without levels is decided by the state fid ([steeringCountOf]).
 */
private suspend fun readSteeringCount(helper: HelperClient): Int? {
    val config = helper.read(WriteAllowlist.STEERING_HEAT_STATE_DEV, WriteAllowlist.STEERING_HEAT_CONFIG_FID)?.toInt()
    val multi = config != null && SentinelDecoder.decodeInt(config) != null && steeringHeatLevels(config) > 0
    val state = if (config == null || multi) null else {
        helper.read(WriteAllowlist.STEERING_HEAT_STATE_DEV, WriteAllowlist.STEERING_HEAT_STATE_FID)?.toInt()
    }
    return steeringCountOf(config, state)
}

/** A short toast with [reason] (or the generic failure) on the main thread; a failed toast is only logged. */
private suspend fun toast(context: Context, reason: String?) {
    val text = reason ?: context.appLocalizedContext().getString(R.string.auto_err_failed)
    guarded("toast") { withContext(Dispatchers.Main) { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() } }
}

private fun isDemo(context: Context): Boolean = runCatching { DemoMode.isOn(context) }.getOrDefault(false)

/** [block], or null after logging any failure but cancellation. */
@Suppress("TooGenericExceptionCaught") // why: a failed read must degrade the key, never crash the app
private suspend fun <T> guarded(what: String, block: suspend () -> T?): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w(TAG, "$what failed: ${e.javaClass.simpleName}")
    null
}

/** The [ActionDef] an automation step holds for [level] of [key], named in the app language. */
internal fun climateAction(key: ClimateKey, level: Int, context: Context, steeringLevels: Int?): ActionDef {
    val lc = context.appLocalizedContext()
    val name = when (key) {
        ClimateKey.STEERING_HEAT -> when {
            level == 0 -> lc.getString(R.string.auto_act_steering_heat_off)
            steeringLevels == 1 -> lc.getString(R.string.auto_act_steering_heat_on)
            else -> LevelFamily.STEERING_HEAT.displayName(level, lc)
        }
        ClimateKey.SEAT_HEAT_DRIVER -> LevelFamily.SEAT_HEAT_DRIVER.displayName(level, lc)
        ClimateKey.SEAT_VENT_DRIVER -> LevelFamily.SEAT_VENT_DRIVER.displayName(level, lc)
        ClimateKey.SEAT_HEAT_PASSENGER -> LevelFamily.SEAT_HEAT_PASSENGER.displayName(level, lc)
        ClimateKey.SEAT_VENT_PASSENGER -> LevelFamily.SEAT_VENT_PASSENGER.displayName(level, lc)
        ClimateKey.SEAT_HEAT_REAR_LEFT -> LevelFamily.SEAT_HEAT_REAR_LEFT.displayName(level, lc)
        ClimateKey.SEAT_HEAT_REAR_RIGHT -> LevelFamily.SEAT_HEAT_REAR_RIGHT.displayName(level, lc)
    }
    return ActionDef(climateCommand(key, level, steeringLevels), name)
}

/**
 * The automation's absolute command for [level] of [key]; 0 is the family's off command. A one-level wheel
 * ([steeringLevels] == 1) is switched by the catalog's on/off pair (the author's on/off path), never by a level.
 * fork-local.
 */
internal fun climateCommand(key: ClimateKey, level: Int, steeringLevels: Int? = null): String = when (key) {
    ClimateKey.STEERING_HEAT -> when {
        level == 0 -> STEERING_HEAT_OFF
        steeringLevels == 1 -> STEERING_HEAT_ON
        else -> LevelFamily.STEERING_HEAT.command(level)
    }
    ClimateKey.SEAT_HEAT_DRIVER -> LevelFamily.SEAT_HEAT_DRIVER.command(level)
    ClimateKey.SEAT_VENT_DRIVER -> LevelFamily.SEAT_VENT_DRIVER.command(level)
    ClimateKey.SEAT_HEAT_PASSENGER -> LevelFamily.SEAT_HEAT_PASSENGER.command(level)
    ClimateKey.SEAT_VENT_PASSENGER -> LevelFamily.SEAT_VENT_PASSENGER.command(level)
    ClimateKey.SEAT_HEAT_REAR_LEFT -> LevelFamily.SEAT_HEAT_REAR_LEFT.command(level)
    ClimateKey.SEAT_HEAT_REAR_RIGHT -> LevelFamily.SEAT_HEAT_REAR_RIGHT.command(level)
}

/** The automation catalog's «Подогрев руля выкл» command. */
internal const val STEERING_HEAT_OFF = "关闭方向盘加热"

/** The automation catalog's «Подогрев руля вкл» command (steering_heat_on). */
internal const val STEERING_HEAT_ON = "方向盘加热"

/**
 * The steering level from the state fid (2=on, 1=off, 0=absent, 65535=no CAN link) and, when on, the gear
 * fid (1..5). A one-level wheel ([levels] == 1) is on = 1, never the gear. Anything else is unknown (null):
 * the key then sends nothing.
 */
internal fun steeringLevelOf(state: Int?, gear: Int?, levels: Int? = null): Int? = when (state) {
    STEERING_OFF -> 0
    STEERING_ON -> if (levels == 1) 1 else gear?.takeIf { it in 1..5 }
    else -> null
}

/**
 * The wheel's level count. Config 2/5 → 3 and 3/6 → 5, like the author's [steeringHeatLevels]. Any other
 * readable config (Leopard 5: an on/off wheel) is decided by the state fid: on or off → 1 level, absent (0)
 * → not equipped (0), no link or unread → unknown (null). An unreadable or sentinel config → null.
 */
internal fun steeringCountOf(config: Int?, state: Int?): Int? {
    if (config == null || SentinelDecoder.decodeInt(config) == null) return null
    val levels = steeringHeatLevels(config)
    if (levels > 0) return levels
    return when (state) {
        STEERING_OFF, STEERING_ON -> 1
        STEERING_ABSENT -> 0
        else -> null
    }
}

private const val STEERING_ABSENT = 0
private const val STEERING_OFF = 1
private const val STEERING_ON = 2

/** Lets the brick reach the [ClimateKeysController] singleton. fork-local. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ClimateKeysEntryPoint {
    fun climateKeysController(): ClimateKeysController
}
