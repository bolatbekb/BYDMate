package com.bydmate.bricks

import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

object OpenMeteoParser {
    fun parse(body: String, fetchedAtMs: Long): WeatherReport = try {
        val root = JSONObject(body)
        val cur = root.optJSONObject("current") ?: throw WeatherParseException("no current")
        val offset = root.optInt("utc_offset_seconds", 0)
        val now = WeatherNow(
            cur.getDouble("temperature_2m"),
            wmoCond(cur.getInt("weather_code")),
            cur.optInt("is_day", 1) == 1,
        )
        val hours = root.optJSONObject("hourly")?.let { h ->
            val t = h.getJSONArray("time"); val v = h.getJSONArray("temperature_2m"); val c = h.getJSONArray("weather_code")
            (0 until t.length()).map { WeatherHour(t.getLong(it), v.getDouble(it), wmoCond(c.getInt(it))) }
        } ?: emptyList()
        val days = root.optJSONObject("daily")?.let { d ->
            val t = d.getJSONArray("time"); val c = d.getJSONArray("weather_code")
            val mx = d.getJSONArray("temperature_2m_max"); val mn = d.getJSONArray("temperature_2m_min")
            (0 until t.length()).map {
                // daily time is the epoch of local midnight
                val date = Instant.ofEpochSecond(t.getLong(it) + offset).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                WeatherDay(date, mn.getDouble(it), mx.getDouble(it), wmoCond(c.getInt(it)))
            }
        } ?: emptyList()
        WeatherReport(now, hours, days, offset, fetchedAtMs)
    } catch (e: JSONException) {
        throw WeatherParseException("bad Open-Meteo body", e)
    }
}
