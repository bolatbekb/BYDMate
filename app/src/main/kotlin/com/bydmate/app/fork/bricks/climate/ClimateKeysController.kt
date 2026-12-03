package com.bydmate.app.fork.bricks.climate

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.bydmate.app.R
import com.bydmate.app.data.autoservice.SentinelDecoder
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
@Suppress("TooGenericExceptionCaught") // why: a failed read or write must degrade the key, never crash the app
class ClimateKeysController @Inject constructor(
    private val dispatcher: ActionDispatcher,
    private val helper: HelperClient,
    @ApplicationContext private val context: Context,
) {
    private val scope = safeScope(TAG, Dispatchers.IO)
    private val inFlight: MutableSet<ClimateKey> = ConcurrentHashMap.newKeySet()
    private val demoLevels = ConcurrentHashMap<ClimateKey, Int>()
    @Volatile private var steeringCount: Int? = null

    private val _state = MutableStateFlow(ClimateKey.entries.associateWith { ClimateKeyState() })
    val state: StateFlow<Map<ClimateKey, ClimateKeyState>> = _state

    /** Re-reads the steering level count and every key's level (tile shown, app resumed). */
    fun refresh() {
        scope.launch {
            if (isDemo(context)) {
                ClimateKey.entries.forEach { k -> set(k) { it.copy(level = demoLevels[k] ?: 0, levels = levelsOf(k, DEMO_STEERING_LEVELS)) } }
                return@launch
            }
            steeringCount = guarded("count") { readSteeringCount(helper) }
            ClimateKey.entries.forEach { k ->
                if (k !in inFlight) {
                    val level = guarded("read $k") { readLevel(k) }
                    set(k) { it.copy(level = level, levels = levelsOf(k, steeringCount)) }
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
                .collect { level -> if (key !in inFlight) set(key) { it.copy(level = level, levels = levelsOf(key, null)) } }
        }
        launch { follow(ClimateKey.SEAT_HEAT_DRIVER) { dispatcher.seatHeatDriverState(it) } }
        launch { follow(ClimateKey.SEAT_VENT_DRIVER) { it?.seatVentDriver } }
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

    private suspend fun carTap(key: ClimateKey) {
        if (key == ClimateKey.STEERING_HEAT && steeringCount == null) steeringCount = readSteeringCount(helper)
        val levels = levelsOf(key, steeringCount)
        val current = readLevel(key)
        set(key) { it.copy(level = current, levels = levels) }
        val target = nextLevel(current, levels)
        if (target == null) {
            Log.i(TAG, "tap $key: level=$current levels=$levels -> nothing sent")
            return
        }
        val action = climateAction(key, target, context)
        val result = dispatcher.dispatch(action, TrackingService.lastData.value)
        Log.i(TAG, "tap $key: level=$current levels=$levels -> '${action.command}' success=${result.success}")
        if (!result.success) {
            toast(context, result.reason)
            val reread = guarded("reread $key") { readLevel(key) }
            set(key) { it.copy(level = reread) }
            return
        }
        val seen = pollFor(key, target)
        Log.i(TAG, "tap $key: wanted=$target car reports=$seen")
        set(key) { it.copy(level = seen) }
    }

    /**
     * Re-reads [key] until it reports [target] or its budget runs out; the last reading. A seat waits longer
     * ([SEAT_POLL_BUDGET_MS]): its level comes from the snapshot, which ticks about every 3 s.
     */
    private suspend fun pollFor(key: ClimateKey, target: Int): Int? {
        val budget = if (key == ClimateKey.STEERING_HEAT) POLL_BUDGET_MS else SEAT_POLL_BUDGET_MS
        var seen = guarded("poll $key") { readLevel(key) }
        var waited = 0L
        while (seen != target && waited < budget) {
            delay(POLL_STEP_MS)
            waited += POLL_STEP_MS
            seen = guarded("poll $key") { readLevel(key) }
        }
        return seen
    }

    private suspend fun demoTap(key: ClimateKey) {
        delay(DEMO_DELAY_MS)
        val levels = levelsOf(key, DEMO_STEERING_LEVELS)
        val next = nextLevel(demoLevels[key] ?: 0, levels) ?: return
        demoLevels[key] = next
        set(key) { it.copy(level = next, levels = levels) }
    }

    /** The key's level as the author's toggle reads it; null = unknown. */
    private suspend fun readLevel(key: ClimateKey): Int? = when (key) {
        ClimateKey.SEAT_HEAT_DRIVER -> dispatcher.seatHeatDriverState(TrackingService.lastData.value)
        ClimateKey.SEAT_VENT_DRIVER -> TrackingService.lastData.value?.seatVentDriver
        ClimateKey.STEERING_HEAT -> {
            val state = helper.read(WriteAllowlist.STEERING_HEAT_STATE_DEV, WriteAllowlist.STEERING_HEAT_STATE_FID)?.toInt()
            val gear = if (state == STEERING_STATE_ON) {
                helper.read(WriteAllowlist.STEERING_HEAT_STATE_DEV, WriteAllowlist.STEERING_HEAT_GEAR_FID)?.toInt()
            } else {
                null
            }
            steeringLevelOf(state, gear)
        }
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

/** The config read the author's steering channel does, but an unreadable config stays null, not 0. */
private suspend fun readSteeringCount(helper: HelperClient): Int? =
    steeringCountOf(helper.read(WriteAllowlist.STEERING_HEAT_STATE_DEV, WriteAllowlist.STEERING_HEAT_CONFIG_FID)?.toInt())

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
internal fun climateAction(key: ClimateKey, level: Int, context: Context): ActionDef {
    val lc = context.appLocalizedContext()
    val name = when (key) {
        ClimateKey.STEERING_HEAT ->
            if (level == 0) lc.getString(R.string.auto_act_steering_heat_off) else LevelFamily.STEERING_HEAT.displayName(level, lc)
        ClimateKey.SEAT_HEAT_DRIVER -> LevelFamily.SEAT_HEAT_DRIVER.displayName(level, lc)
        ClimateKey.SEAT_VENT_DRIVER -> LevelFamily.SEAT_VENT_DRIVER.displayName(level, lc)
    }
    return ActionDef(climateCommand(key, level), name)
}

/** The automation's absolute command for [level] of [key]; 0 is the family's off command. fork-local. */
internal fun climateCommand(key: ClimateKey, level: Int): String = when (key) {
    ClimateKey.STEERING_HEAT -> if (level == 0) STEERING_HEAT_OFF else LevelFamily.STEERING_HEAT.command(level)
    ClimateKey.SEAT_HEAT_DRIVER -> LevelFamily.SEAT_HEAT_DRIVER.command(level)
    ClimateKey.SEAT_VENT_DRIVER -> LevelFamily.SEAT_VENT_DRIVER.command(level)
}

/** The automation catalog's «Подогрев руля выкл» command. */
internal const val STEERING_HEAT_OFF = "关闭方向盘加热"

/**
 * The steering level from the state fid (2=on, 1=off, 0=absent, 65535=no CAN link) and, when on, the gear
 * fid (1..5). Anything else is unknown (null): the key then sends nothing.
 */
internal fun steeringLevelOf(state: Int?, gear: Int?): Int? = when (state) {
    1 -> 0
    2 -> gear?.takeIf { it in 1..5 }
    else -> null
}

/** The level count from the config fid like the author's [steeringHeatLevels]; null when unreadable or a sentinel. */
internal fun steeringCountOf(config: Int?): Int? =
    if (config == null || SentinelDecoder.decodeInt(config) == null) null else steeringHeatLevels(config)

/** Lets the brick reach the [ClimateKeysController] singleton. fork-local. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ClimateKeysEntryPoint {
    fun climateKeysController(): ClimateKeysController
}
