package com.bydmate.app.fork.weather

import android.content.Context
import com.bydmate.app.fork.bricks.BrickLayoutStore
import com.bydmate.bricks.WeatherCity
import com.bydmate.bricks.WeatherLocationCodec
import com.bydmate.bricks.WeatherLocationSetting
import com.bydmate.bricks.WeatherMode
import com.bydmate.bricks.cityOf
import com.bydmate.bricks.firstWeatherCity
import com.bydmate.bricks.seedLocation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The one app-wide weather location (decision A): every fork theme with a forecast (Graphite, «Моя панель»)
 * reads [state] and shows the same point. GPS mode → the car's fix (a dash with no fix); city mode → that
 * city, GPS ignored. Stored in [PREFS]; on first run migrated from the old Graphite city, else GPS.
 * Safe to use from any thread.
 */
object WeatherLocation {
    private const val PREFS = "bydmate_weather_location"
    private const val KEY = "setting"

    // The old Graphite weather city (its own prefs file/keys), read once for migration.
    private const val GRAPHITE_PREFS = "bydmate_home"
    private const val G_NAME = "weather_city_name"
    private const val G_LAT = "weather_city_lat"
    private const val G_LON = "weather_city_lon"

    private val lock = Any()
    private var prefs: android.content.SharedPreferences? = null
    private var started = false

    private val _state = MutableStateFlow(WeatherLocationSetting(WeatherMode.GPS, null))
    val state: StateFlow<WeatherLocationSetting> = _state.asStateFlow()

    /** Loads the saved location once (off the main thread). A value set before init wins over storage. */
    fun init(context: Context): Unit = synchronized(lock) {
        if (started) return
        started = true
        runCatching {
            val app = context.applicationContext
            val p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val own = p.getString(KEY, null)
            val setting = if (own != null) {
                WeatherLocationCodec.decode(own)
            } else {
                // Seed once (spec §5): the old Graphite city, else the first «Погода» brick's city in the
                // saved «Моя панель» layout, else GPS.
                val g = app.getSharedPreferences(GRAPHITE_PREFS, Context.MODE_PRIVATE)
                val graphiteCity = cityOf(g.getString(G_NAME, null), g.getString(G_LAT, null), g.getString(G_LON, null))
                val panelCity = runCatching {
                    val bp = app.getSharedPreferences(BrickLayoutStore.PREFS_NAME, Context.MODE_PRIVATE)
                    firstWeatherCity(BrickLayoutStore(bp).load(isPhev = false))
                }.getOrNull()
                seedLocation(graphiteCity ?: panelCity)
                    .also { p.edit().putString(KEY, WeatherLocationCodec.encode(it)).apply() } // persist the seed once
            }
            prefs = p
            _state.value = setting
        }
    }

    /** Follow the car's GPS. */
    fun useGps(context: Context): Unit = write(context, WeatherLocationSetting(WeatherMode.GPS, null))

    /** Pin a city (GPS ignored, decision A). */
    fun selectCity(context: Context, city: WeatherCity): Unit =
        write(context, WeatherLocationSetting(WeatherMode.CITY, city))

    private fun write(context: Context, s: WeatherLocationSetting): Unit = synchronized(lock) {
        started = true // a user choice wins over a later init()
        _state.value = s
        val p = prefs ?: runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }.getOrNull()?.also { prefs = it }
        runCatching { p?.edit()?.putString(KEY, WeatherLocationCodec.encode(s))?.apply() }
    }
}
