package com.bydmate.bricks

import java.time.LocalDate
import java.util.Locale

enum class WeatherCond { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SHOWERS, SLEET, SNOW, THUNDER, THUNDER_HAIL, UNKNOWN }

/** Extras are null when Open-Meteo did not send them (or the cache was written before they existed). Wind in m/s. */
data class WeatherNow(
    val tempC: Double,
    val cond: WeatherCond,
    val isDay: Boolean,
    val feelsC: Double? = null,
    val humidity: Int? = null,
    val windMs: Double? = null,
    val gustMs: Double? = null,
    val uv: Double? = null,
    val precipProb: Int? = null,
)
data class WeatherHour(
    val epochSec: Long,
    val tempC: Double,
    val cond: WeatherCond,
    val isDay: Boolean? = null,
    val precipProb: Int? = null,
)
data class WeatherDay(val date: LocalDate, val minC: Double, val maxC: Double, val cond: WeatherCond)
data class WeatherReport(
    val now: WeatherNow,
    val hours: List<WeatherHour>,
    val days: List<WeatherDay>,
    val utcOffsetSec: Int,
    val fetchedAtMs: Long,
)

class WeatherParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Weather sources. Only Open-Meteo for now (owner); the enum keeps room for another one. */
enum class WeatherProvider {
    OPEN_METEO;

    fun url(lat: Double, lon: Double): String = when (this) {
        OPEN_METEO -> WeatherUrls.openMeteo(lat, lon)
    }

    fun parse(body: String, fetchedAtMs: Long): WeatherReport = when (this) {
        OPEN_METEO -> OpenMeteoParser.parse(body, fetchedAtMs)
    }
}

/** WMO weather_code (Open-Meteo) to a condition. */
@Suppress("CyclomaticComplexMethod") // a flat code table
fun wmoCond(code: Int): WeatherCond = when (code) {
    0 -> WeatherCond.CLEAR
    1, 2 -> WeatherCond.PARTLY
    3 -> WeatherCond.CLOUDY
    45, 48 -> WeatherCond.FOG
    51, 53, 55 -> WeatherCond.DRIZZLE
    56, 57, 66, 67 -> WeatherCond.SLEET
    61, 63, 65 -> WeatherCond.RAIN
    71, 73, 75, 77, 85, 86 -> WeatherCond.SNOW
    in 80..82 -> WeatherCond.SHOWERS
    95 -> WeatherCond.THUNDER
    96, 99 -> WeatherCond.THUNDER_HAIL
    else -> WeatherCond.UNKNOWN
}

/** Whole degrees with U+2212 minus; "−0" is shown as "0°". */
fun tempText(c: Double): String {
    val r = Math.round(c)
    return if (r < 0) "−${-r}°" else "$r°"
}

/** Two decimals, locale-independent; "-0.00" is shown as "0.00". */
fun coordText(x: Double): String =
    String.format(Locale.ROOT, "%.2f", Math.round(x * 100) / 100.0).let { if (it == "-0.00") "0.00" else it }
