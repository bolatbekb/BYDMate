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
}
