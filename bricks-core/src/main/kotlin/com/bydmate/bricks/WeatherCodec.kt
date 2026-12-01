package com.bydmate.bricks

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Persists the last reports per query key; garbage decodes to an empty map. JSON has no NaN or
 * infinity (JSONObject.put throws on them): such hours and days are dropped, and a report whose
 * current temperature is not finite is not written at all.
 */
object WeatherCodec {
    fun encode(states: Map<String, WeatherReport>): String {
        val o = JSONObject()
        states.forEach { (k, r) -> if (r.now.tempC.isFinite()) o.put(k, report(r)) }
        return o.toString()
    }

    fun decode(raw: String?): Map<String, WeatherReport> {
        if (raw.isNullOrBlank()) return emptyMap()
        val o = try { JSONObject(raw) } catch (_: Exception) { return emptyMap() }
        val out = LinkedHashMap<String, WeatherReport>()
        for (k in o.keys()) {
            try { out[k] = parse(o.getJSONObject(k)) } catch (_: Exception) { /* skip a broken entry */ }
        }
        return out
    }

    private fun report(r: WeatherReport) = JSONObject()
        .put("now", JSONObject().put("t", r.now.tempC).put("c", r.now.cond.name).put("d", r.now.isDay))
        .put("hours", JSONArray().also { a ->
            r.hours.filter { it.tempC.isFinite() }.forEach { a.put(JSONObject().put("e", it.epochSec).put("t", it.tempC).put("c", it.cond.name)) }
        })
        .put("days", JSONArray().also { a ->
            r.days.filter { it.minC.isFinite() && it.maxC.isFinite() }.forEach {
                a.put(JSONObject().put("d", it.date.toString()).put("lo", it.minC).put("hi", it.maxC).put("c", it.cond.name))
            }
        })
        .put("off", r.utcOffsetSec).put("at", r.fetchedAtMs)

    private fun cond(s: String) = WeatherCond.valueOf(s)

    private fun parse(o: JSONObject): WeatherReport {
        val n = o.getJSONObject("now")
        val hs = o.getJSONArray("hours"); val ds = o.getJSONArray("days")
        return WeatherReport(
            WeatherNow(n.getDouble("t"), cond(n.getString("c")), n.getBoolean("d")),
            (0 until hs.length()).map { hs.getJSONObject(it).let { h -> WeatherHour(h.getLong("e"), h.getDouble("t"), cond(h.getString("c"))) } },
            (0 until ds.length()).map {
                ds.getJSONObject(it).let { d ->
                    WeatherDay(LocalDate.parse(d.getString("d")), d.getDouble("lo"), d.getDouble("hi"), cond(d.getString("c")))
                }
            },
            o.getInt("off"), o.getLong("at"),
        )
    }
}
