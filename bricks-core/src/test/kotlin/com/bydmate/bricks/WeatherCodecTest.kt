package com.bydmate.bricks

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherCodecTest {
    @Test fun reportsRoundTrip() {
        val r = WeatherReport(WeatherNow(-3.4, WeatherCond.SNOW, false),
            listOf(WeatherHour(1_796_072_400L, 1.5, WeatherCond.RAIN), WeatherHour(1_796_076_000L, -2.0, WeatherCond.UNKNOWN)),
            listOf(WeatherDay(LocalDate.of(2026, 12, 1), -5.0, 1.0, WeatherCond.CLEAR)), 10_800, 123_456L)
        val m = mapOf("open-meteo|auto" to r, "open-meteo|55.76,37.62" to r.copy(hours = emptyList(), days = emptyList()))
        assertEquals(m, WeatherCodec.decode(WeatherCodec.encode(m)))
    }
    @Test fun garbageIsEmpty() {
        assertEquals(emptyMap<String, WeatherReport>(), WeatherCodec.decode("zzz"))
        assertEquals(emptyMap<String, WeatherReport>(), WeatherCodec.decode(null))
        assertEquals(emptyMap<String, WeatherReport>(), WeatherCodec.decode("[1]"))
    }
    @Test fun badEntryIsSkipped() {
        val ok = WeatherReport(WeatherNow(1.0, WeatherCond.CLEAR, true), emptyList(), emptyList(), 0, 5L)
        val raw = WeatherCodec.encode(mapOf("a" to ok)).dropLast(1) + ""","b":{"now":5}}"""
        assertEquals(mapOf("a" to ok), WeatherCodec.decode(raw))
    }
    @Test fun nonFiniteValuesNeverThrow() {
        val ok = WeatherReport(WeatherNow(1.0, WeatherCond.CLEAR, true),
            listOf(WeatherHour(1L, Double.POSITIVE_INFINITY, WeatherCond.RAIN), WeatherHour(2L, 2.0, WeatherCond.RAIN)),
            listOf(WeatherDay(LocalDate.of(2026, 12, 1), Double.NaN, 1.0, WeatherCond.CLEAR)), 0, 5L)
        val bad = ok.copy(now = WeatherNow(Double.NaN, WeatherCond.CLEAR, true))
        val back = WeatherCodec.decode(WeatherCodec.encode(mapOf("a" to ok, "b" to bad)))
        assertEquals(mapOf("a" to ok.copy(hours = listOf(WeatherHour(2L, 2.0, WeatherCond.RAIN)), days = emptyList())), back)
    }
    @Test fun roundTripExtras() {
        val r = WeatherReport(WeatherNow(2.0, WeatherCond.CLOUDY, true, 0.0, 75, 2.79, 6.2, 1.0, 0),
            listOf(WeatherHour(1L, 1.0, WeatherCond.RAIN, false, 80), WeatherHour(2L, 2.0, WeatherCond.RAIN, true, null)),
            emptyList(), 0, 5L)
        assertEquals(mapOf("a" to r), WeatherCodec.decode(WeatherCodec.encode(mapOf("a" to r))))
    }
    @Test fun decodesOldCache() {
        val raw = """{"a":{"now":{"t":-3.4,"c":"SNOW","d":false},"hours":[{"e":1,"t":1.5,"c":"RAIN"}],""" +
            """"days":[{"d":"2026-12-01","lo":-5.0,"hi":1.0,"c":"CLEAR"}],"off":10800,"at":123}}"""
        val r = WeatherCodec.decode(raw).getValue("a")
        assertEquals(WeatherNow(-3.4, WeatherCond.SNOW, false), r.now)
        assertEquals(listOf(WeatherHour(1L, 1.5, WeatherCond.RAIN)), r.hours)
    }
    @Test fun oldThunderStaysThunderAndHailRoundTrips() {
        // the cache stores condition names: an entry written before THUNDER_HAIL existed keeps THUNDER
        val raw = """{"a":{"now":{"t":20.0,"c":"THUNDER","d":true},"hours":[{"e":1,"t":19.0,"c":"THUNDER"}],""" +
            """"days":[{"d":"2026-12-01","lo":15.0,"hi":25.0,"c":"THUNDER"}],"off":0,"at":5}}"""
        val r = WeatherCodec.decode(raw).getValue("a")
        assertEquals(WeatherCond.THUNDER, r.now.cond)
        assertEquals(WeatherCond.THUNDER, r.hours.single().cond)
        assertEquals(WeatherCond.THUNDER, r.days.single().cond)
        val hail = r.copy(now = r.now.copy(cond = WeatherCond.THUNDER_HAIL))
        assertEquals(mapOf("a" to hail), WeatherCodec.decode(WeatherCodec.encode(mapOf("a" to hail))))
    }
    @Test fun nonFiniteExtrasDropped() {
        val r = WeatherReport(WeatherNow(1.0, WeatherCond.CLEAR, true, windMs = Double.NaN, uv = 2.0), emptyList(), emptyList(), 0, 5L)
        val back = WeatherCodec.decode(WeatherCodec.encode(mapOf("a" to r))).getValue("a")
        assertEquals(WeatherNow(1.0, WeatherCond.CLEAR, true, uv = 2.0), back.now)
    }
}
