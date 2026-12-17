package com.bydmate.app.fork.air

import android.content.Context
import com.bydmate.app.data.autoservice.Pm25
import com.bydmate.app.demo.DemoMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * «Записывать PM2.5 снаружи в поездках»: off by default (the samples carry GPS coordinates). [sensorSeen] — the car
 * has answered a PM2.5 value at least once: the settings row is worth showing, and the home writes «—» on a failed read. fork-local.
 */
object AirTrackSettings {
    private const val PREFS = "bydmate_air"
    private const val PREFS_DEMO = "bydmate_air_demo"
    private const val KEY_RECORD = "record_outside_pm25"
    private const val KEY_SEEN = "sensor_seen"

    private val recordState = MutableStateFlow(false)
    val record: StateFlow<Boolean> = recordState.asStateFlow()

    private val seenState = MutableStateFlow(false)
    val sensorSeen: StateFlow<Boolean> = seenState.asStateFlow()

    @Volatile private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val p = prefs(context)
            recordState.value = p.getBoolean(KEY_RECORD, false)
            seenState.value = p.getBoolean(KEY_SEEN, false) || DemoMode.isOn(context)
            loaded = true
        }
    }

    fun setRecord(context: Context, on: Boolean) {
        load(context)
        recordState.value = on
        prefs(context).edit().putBoolean(KEY_RECORD, on).apply()
    }

    /** Called with every PM2.5 read: the first real value (either side) marks the sensor as present for good. */
    fun onReading(context: Context, pm: Pm25?) {
        val answered = pm != null && (pm.inside != null || pm.outside != null)
        if (seenState.value || !answered) return
        seenState.value = true
        prefs(context).edit().putBoolean(KEY_SEEN, true).apply()
    }

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(if (DemoMode.isOn(context)) PREFS_DEMO else PREFS, Context.MODE_PRIVATE)
}
