package com.bydmate.bricks

/** How the one weather location is chosen: by the car's GPS, or a fixed city (decision A: a city ignores GPS). */
enum class WeatherMode { GPS, CITY }

/** The single app-wide weather location: a mode and, for [WeatherMode.CITY], the chosen city. */
data class WeatherLocationSetting(val mode: WeatherMode, val city: WeatherCity?)

/** The forecast request for this setting: the city in CITY mode, else «where the car is» (GPS). */
fun WeatherLocationSetting.query(): WeatherQuery =
    WeatherQuery(if (mode == WeatherMode.CITY) city else null)

/**
 * The GPS fix to use for the forecast: the real fix in GPS mode, null in CITY mode so the city is not
 * overridden by GPS (decision A — a chosen city is shown regardless of where the car is).
 */
fun WeatherLocationSetting.fixFor(fix: Pair<Double, Double>?): Pair<Double, Double>? =
    if (mode == WeatherMode.GPS) fix else null

/** A city from saved text parts: null if a part is missing, blank, not a number, or out of range. */
fun cityOf(name: String?, lat: String?, lon: String?): WeatherCity? {
    val n = name?.takeIf { it.isNotBlank() } ?: return null
    val la = lat?.toDoubleOrNull() ?: return null
    val lo = lon?.toDoubleOrNull() ?: return null
    return if (validPlace(la, lo)) WeatherCity(n, la, lo) else null
}

/** Migration seed: a saved city becomes CITY mode, nothing becomes GPS. */
fun seedLocation(savedCity: WeatherCity?): WeatherLocationSetting =
    if (savedCity != null) WeatherLocationSetting(WeatherMode.CITY, savedCity)
    else WeatherLocationSetting(WeatherMode.GPS, null)

/**
 * Text codec of [WeatherLocationSetting]: `L1|mode|lat|lon|name` (name last, may contain anything but a
 * newline; lat/lon never contain `|`). Any damage, a missing part, a blank name or an out-of-range place
 * decodes to GPS — the safe default, never a made-up place.
 */
object WeatherLocationCodec {
    private const val HEAD = "L1"
    private const val PARTS = 5
    private val GPS = WeatherLocationSetting(WeatherMode.GPS, null)

    fun encode(s: WeatherLocationSetting): String {
        val c = s.city
        return if (s.mode == WeatherMode.CITY && c != null) {
            listOf(HEAD, "CITY", c.lat.toString(), c.lon.toString(), c.name).joinToString("|")
        } else {
            listOf(HEAD, "GPS", "", "", "").joinToString("|")
        }
    }

    fun decode(raw: String?): WeatherLocationSetting {
        val parts = raw?.split("|", limit = PARTS) ?: return GPS
        if (parts.size != PARTS || parts[0] != HEAD || parts[1] != "CITY") return GPS
        val lat = parts[2].toDoubleOrNull() ?: return GPS
        val lon = parts[3].toDoubleOrNull() ?: return GPS
        val name = parts[4].takeIf { it.isNotBlank() } ?: return GPS
        return if (validPlace(lat, lon)) WeatherLocationSetting(WeatherMode.CITY, WeatherCity(name, lat, lon)) else GPS
    }
}
