package com.bydmate.app.fork.air

import android.content.Context
import android.util.Log
import com.bydmate.app.data.autoservice.Pm25
import com.bydmate.app.data.autoservice.Pm25Reader
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.fork.safeScope
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * PM2.5 for the automation conditions «PM2.5 снаружи / в салоне». The car is read once a minute and only on demand:
 * while a rule asks for the value (the engine evaluates every 3 s), plus [WANT_HOLD_MS] after the last ask. Before
 * the first read, or with no sensor, the value is null and the condition is false. fork-local.
 */
object AirNow {
    const val PARAM_OUT = "PM25Out"
    const val PARAM_IN = "PM25In"
    val PARAMS = setOf(PARAM_OUT, PARAM_IN)

    private const val TAG = "AirNow"
    internal const val POLL_MS = 60_000L
    internal const val WANT_HOLD_MS = 120_000L
    /** A reading older than this is not given to a rule. */
    internal const val STALE_MS = 180_000L

    @Volatile private var last: Pm25? = null
    @Volatile private var lastAt = 0L
    @Volatile private var wantedAt = 0L
    @Volatile private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        val demo = DemoMode.isOn(app)
        val reader = EntryPointAccessors.fromApplication(app, AirTrackRecorder.Deps::class.java).pm25Reader()
        safeScope(TAG).launch(Dispatchers.IO) {
            while (true) {
                if (System.currentTimeMillis() - wantedAt <= WANT_HOLD_MS) poll(demo, reader)
                delay(POLL_MS)
            }
        }
    }

    @Suppress("TooGenericExceptionCaught") // a failed read is no data for the rules, never kills the loop
    private suspend fun poll(demo: Boolean, reader: Pm25Reader) {
        try {
            val now = System.currentTimeMillis()
            last = if (demo) demoReading(now) else reader.read() // a failed / empty read is «no data», not the old value
            lastAt = now
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            last = null
            Log.w(TAG, "pm25 read failed", e)
        }
    }

    /** The engine's value of [param] (µg/m³), or null; every call keeps the minute poll going. */
    fun value(param: String): Double? {
        val now = System.currentTimeMillis()
        wantedAt = now
        return pick(param, last, lastAt, now)
    }

    internal fun pick(param: String, pm: Pm25?, at: Long, now: Long): Double? {
        if (pm == null || now - at > STALE_MS) return null
        return when (param) {
            PARAM_OUT -> pm.outside?.toDouble()
            PARAM_IN -> pm.inside?.toDouble()
            else -> null
        }
    }

    /** The demo car: a clean cabin, the street on a slow wave between clean and unhealthy air. */
    private fun demoReading(now: Long) =
        Pm25(inside = 12, outside = (40 + 35 * sin(now / 600_000.0)).roundToInt(), levelIn = 1, levelOut = 3)
}
