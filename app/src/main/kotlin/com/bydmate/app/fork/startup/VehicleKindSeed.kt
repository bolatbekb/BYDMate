package com.bydmate.app.fork.startup

import android.content.Context
import android.content.SharedPreferences
import com.bydmate.app.data.nativestack.VehicleKind

/**
 * fork: the car type the last run confirmed, so the app's first frame already knows it (owner 2026-12-10: on a cold
 * start the PHEV bricks and «Кластер» appeared a beat after the rest). [VehicleKindMonitor] starts from [initial]
 * instead of UNKNOWN; its cache read still replaces the seed ([provisional]), so the service's cold-start steps see
 * the cached type exactly as before. Written only by a confirmation from the car, never by the cache or the demo.
 */
object VehicleKindSeed {
    private const val PREFS = "fork_vehicle_kind"
    private const val KEY = "kind"

    @Volatile private var prefs: SharedPreferences? = null
    @Volatile private var start: VehicleKind = VehicleKind.UNKNOWN
    @Volatile private var confirmedThisRun = false

    /** Reads the seed; call before the monitor is built (BYDMateApp, before Hilt injects). */
    fun init(context: Context) {
        runCatching { init(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)) }
    }

    internal fun init(prefs: SharedPreferences?) {
        this.prefs = prefs
        start = VehicleKind.entries.firstOrNull { it.name == prefs?.getString(KEY, null) && it != VehicleKind.UNKNOWN }
            ?: VehicleKind.UNKNOWN
        confirmedThisRun = false
    }

    /** The type to start with: the last confirmed one, UNKNOWN on the first run. */
    fun initial(): VehicleKind = start

    /** True until the car confirms a type in this run: until then the cache may replace the seed. */
    fun provisional(): Boolean = !confirmedThisRun

    /** The car confirmed [kind]: remembered for the next run's first frame. */
    fun confirmed(kind: VehicleKind) {
        confirmedThisRun = true
        if (kind != VehicleKind.UNKNOWN) prefs?.edit()?.putString(KEY, kind.name)?.apply()
    }
}
