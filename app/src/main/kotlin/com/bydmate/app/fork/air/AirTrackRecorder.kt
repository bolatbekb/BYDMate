package com.bydmate.app.fork.air

import android.content.Context
import android.location.Location
import android.util.Log
import com.bydmate.app.data.autoservice.Pm25Reader
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.fork.air.data.AirDatabase
import com.bydmate.app.fork.air.data.AirSample
import com.bydmate.app.fork.safeScope
import com.bydmate.app.service.TrackingService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Writes the outside PM2.5 with the GPS fix once a minute while a trip is on (the ignition session of the tracking
 * service) and the switch is on. No sensor, no outside value or no fresh fix — that minute is skipped. The car is
 * read only while recording: nothing is polled with the switch off. fork-local.
 */
object AirTrackRecorder {
    private const val TAG = "AirTrack"
    internal const val SAMPLE_MS = 60_000L
    /** A fix older than this is not where the car is now. */
    internal const val FIX_FRESH_MS = 120_000L

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun pm25Reader(): Pm25Reader
    }

    @Volatile private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        AirTrackSettings.load(app)
        AirNow.start(app) // the automation's PM2.5 conditions: polls only while a rule asks
        val demo = DemoMode.isOn(app)
        val reader = EntryPointAccessors.fromApplication(app, Deps::class.java).pm25Reader()
        safeScope(TAG).launch(Dispatchers.IO) {
            combine(AirTrackSettings.record, TrackingService.sessionStartedAt) { on, session -> on && session != null }
                .distinctUntilChanged()
                .collectLatest { active ->
                    if (!active) return@collectLatest
                    Log.d(TAG, "recording on")
                    while (true) {
                        sampleOnce(app, demo, reader)
                        delay(SAMPLE_MS)
                    }
                }
        }
    }

    @Suppress("TooGenericExceptionCaught") // a failed read or write skips one minute, never the loop
    private suspend fun sampleOnce(app: Context, demo: Boolean, reader: Pm25Reader) {
        try {
            val now = System.currentTimeMillis()
            val pm = if (demo) null else reader.read()
            AirTrackSettings.onReading(app, pm)
            val out = if (demo) demoOutside(now) else pm?.outside
            val sample = airSample(out, TrackingService.lastLocation.value?.toAirFix(), now) ?: return
            AirDatabase.get(app).dao().insert(sample)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "sample failed", e)
        }
    }

    /** The demo car's street: a slow wave between clean and unhealthy air. */
    private fun demoOutside(now: Long): Int = (40 + 35 * sin(now / 600_000.0)).roundToInt()
}

/** A GPS fix as the recorder needs it. */
internal data class AirFix(val lat: Double, val lon: Double, val time: Long, val accuracy: Float?)

internal fun Location.toAirFix(): AirFix = AirFix(latitude, longitude, time, if (hasAccuracy()) accuracy else null)

/** The sample of one minute, or null: no outside value, no fix, a (0, 0) fix or one older than [AirTrackRecorder.FIX_FRESH_MS]. */
internal fun airSample(outside: Int?, fix: AirFix?, now: Long): AirSample? {
    if (outside == null || fix == null) return null
    if (now - fix.time > AirTrackRecorder.FIX_FRESH_MS) return null
    if (fix.lat == 0.0 && fix.lon == 0.0) return null
    return AirSample(ts = now, lat = fix.lat, lon = fix.lon, accuracyM = fix.accuracy, pm25Out = outside)
}
