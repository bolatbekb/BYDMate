package com.bydmate.app.demo

import android.content.Context
import android.content.Intent
import kotlin.system.exitProcess

/**
 * DEMO mode: the app runs against a simulated car and a separate seeded database, so every
 * screen can be looked at on an emulator. The real database and settings are never touched.
 *
 * The flag is read once per process: data sources and the database are singletons, so a
 * switch saves the flag and restarts the process. fork-local.
 */
object DemoMode {
    private const val PREFS = "bydmate_demo"
    private const val KEY_ON = "demo_on"
    private const val KEY_PARKED = "demo_parked"

    /** The demo database file, next to the real one (bydmate.db). */
    const val DB_FILE = "bydmate_demo.db"

    @Volatile private var cached: Boolean? = null

    /**
     * The simulated car stands in P at 0 km/h instead of its drive/park cycle, so the parts that work
     * only when parked (the «Конструктор» editor) can be tried at any time. Read on the first isOn().
     */
    @Volatile var parked: Boolean = false
        private set

    fun isOn(context: Context): Boolean = cached ?: runCatching {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        parked = prefs.getBoolean(KEY_PARKED, false)
        prefs.getBoolean(KEY_ON, false)
    }.getOrDefault(false).also { cached = it }

    /** Switches [parked]; takes effect at once, no restart. */
    fun setParked(context: Context, on: Boolean) {
        parked = on
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_PARKED, on).apply()
    }

    /** Database file for this process: the demo one when demo is on. */
    fun dbFile(context: Context, realFile: String): String = if (isOn(context)) DB_FILE else realFile

    /** Saves the flag and restarts the app into the other mode. */
    fun setAndRestart(context: Context, on: Boolean) {
        val app = context.applicationContext
        // commit(), not apply(): the process is killed right after.
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).commit()
        val launch = app.packageManager.getLaunchIntentForPackage(app.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (launch != null) app.startActivity(launch)
        exitProcess(0)
    }
}
