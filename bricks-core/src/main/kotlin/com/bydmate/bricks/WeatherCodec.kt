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

    /** Writes an optional number only when present and finite. */
    private fun JSONObject.putNum(k: String, v: Number?): JSONObject =
        if (v != null && v.toDouble().isFinite()) put(k, v) else this

    private fun report(r: WeatherReport) = JSONObject()
        .put("now", JSONObject().put("t", r.now.tempC).put("c", r.now.cond.name).put("d", r.now.isDay)
            .putNum("fl", r.now.feelsC).putNum("hu", r.now.humidity).putNum("wi", r.now.windMs)
            .putNum("gu", r.now.gustMs).putNum("uv", r.now.uv).putNum("pp", r.now.precipProb))
        .put("hours", JSONArray().also { a ->
            r.hours.filter { it.tempC.isFinite() }.forEach {
                a.put(JSONObject().put("e", it.epochSec).put("t", it.tempC).put("c", it.cond.name).also { o ->
                    it.isDay?.let { d -> o.put("d", d) }
                    o.putNum("pp", it.precipProb)
                })
            }
        })
        .put("days", JSONArray().also { a ->
            r.days.filter { it.minC.isFinite() && it.maxC.isFinite() }.forEach {
                a.put(JSONObject().put("d", it.date.toString()).put("lo", it.minC).put("hi", it.maxC).put("c", it.cond.name))
            }
        })
        .put("off", r.utcOffsetSec).put("at", r.fetchedAtMs)

    private fun JSONObject.optNum(k: String): Double? = if (has(k) && !isNull(k)) getDouble(k) else null

    private fun cond(s: String) = WeatherCond.valueOf(s)

    private fun parse(o: JSONObject): WeatherReport {
        val n = o.getJSONObject("now")
        val hs = o.getJSONArray("hours"); val ds = o.getJSONArray("days")
        return WeatherReport(
            WeatherNow(
                n.getDouble("t"), cond(n.getString("c")), n.getBoolean("d"),
                n.optNum("fl"), n.optNum("hu")?.toInt(), n.optNum("wi"), n.optNum("gu"), n.optNum("uv"), n.optNum("pp")?.toInt(),
            ),
            (0 until hs.length()).map {
                hs.getJSONObject(it).let { h ->
                    WeatherHour(
                        h.getLong("e"), h.getDouble("t"), cond(h.getString("c")),
                        if (h.has("d")) h.getBoolean("d") else null, h.optNum("pp")?.toInt(),
                    )
                }
            },
            (0 until ds.length()).map {
                ds.getJSONObject(it).let { d ->
                    WeatherDay(LocalDate.parse(d.getString("d")), d.getDouble("lo"), d.getDouble("hi"), cond(d.getString("c")))
                }
            },
            o.getInt("off"), o.getLong("at"),
        )
    }
}
