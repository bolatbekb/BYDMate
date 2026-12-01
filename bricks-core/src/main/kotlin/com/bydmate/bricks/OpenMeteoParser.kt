package com.bydmate.bricks

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneOffset

object OpenMeteoParser {
    private const val HALF_DAY_SEC = 43_200

    /**
     * `current` and `utc_offset_seconds` are required (timezone=auto always sends the offset) and read strictly.
     * A missing `is_day` counts as day. Hourly and daily are best-effort: a missing array gives an empty list,
     * and entries are read up to the shortest array, skipping any entry with a JSON null.
     */
    fun parse(body: String, fetchedAtMs: Long): WeatherReport = try {
        val root = JSONObject(body)
        val cur = root.optJSONObject("current") ?: throw WeatherParseException("no current")
        if (!root.has("utc_offset_seconds")) throw WeatherParseException("no utc_offset_seconds")
        val offset = root.getInt("utc_offset_seconds")
        val now = WeatherNow(
            cur.getDouble("temperature_2m"),
            wmoCond(cur.getInt("weather_code")),
            cur.optInt("is_day", 1) == 1,
        )
        WeatherReport(now, hours(root.optJSONObject("hourly")), days(root.optJSONObject("daily"), offset), offset, fetchedAtMs)
    } catch (e: JSONException) {
        throw WeatherParseException("bad Open-Meteo body", e)
    }

    private fun hours(h: JSONObject?): List<WeatherHour> {
        val t = h?.optJSONArray("time"); val v = h?.optJSONArray("temperature_2m"); val c = h?.optJSONArray("weather_code")
        return rows(t, v, c) { i -> WeatherHour(t!!.getLong(i), v!!.getDouble(i), wmoCond(c!!.getInt(i))) }
    }

    private fun days(d: JSONObject?, offset: Int): List<WeatherDay> {
        val t = d?.optJSONArray("time"); val c = d?.optJSONArray("weather_code")
        val mx = d?.optJSONArray("temperature_2m_max"); val mn = d?.optJSONArray("temperature_2m_min")
        return rows(t, c, mx, mn) { i ->
            // daily time is the epoch of local midnight; +12h keeps the date right across DST shifts
            val date = Instant.ofEpochSecond(t!!.getLong(i) + offset + HALF_DAY_SEC).atZone(ZoneOffset.UTC).toLocalDate()
            WeatherDay(date, mn!!.getDouble(i), mx!!.getDouble(i), wmoCond(c!!.getInt(i)))
        }
    }

    private fun <T> rows(vararg arrays: JSONArray?, build: (Int) -> T): List<T> {
        if (arrays.any { it == null }) return emptyList()
        val n = arrays.minOf { it!!.length() }
        return (0 until n).filter { i -> arrays.none { it!!.isNull(i) } }.mapNotNull { i ->
            try { build(i) } catch (_: JSONException) { null }
        }
    }
}
