package com.bydmate.bricks

import com.bydmate.bricks.WeatherCond.CLEAR
import com.bydmate.bricks.WeatherCond.CLOUDY
import com.bydmate.bricks.WeatherCond.DRIZZLE
import com.bydmate.bricks.WeatherCond.FOG
import com.bydmate.bricks.WeatherCond.PARTLY
import com.bydmate.bricks.WeatherCond.RAIN
import com.bydmate.bricks.WeatherCond.SHOWERS
import com.bydmate.bricks.WeatherCond.SLEET
import com.bydmate.bricks.WeatherCond.SNOW
import com.bydmate.bricks.WeatherCond.THUNDER
import com.bydmate.bricks.WeatherCond.UNKNOWN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeatherParseTest {
    private fun res(n: String) = javaClass.getResource("/weather/$n")!!.readText()
    private val at = 1_796_115_600_000L
    private val d1 = LocalDate.of(2026, 12, 1); private val d2 = LocalDate.of(2026, 12, 2)

    @Test fun openMeteo() {
        val r = OpenMeteoParser.parse(res("open-meteo.json"), at)
        assertEquals(WeatherNow(-3.4, SNOW, true), r.now)
        assertEquals(listOf(WeatherHour(1_796_115_600L, -3.4, SNOW), WeatherHour(1_796_119_200L, -3.9, CLOUDY),
            WeatherHour(1_796_122_800L, -4.5, CLOUDY)), r.hours)
        assertEquals(listOf(WeatherDay(d1, -6.8, -1.2, SNOW), WeatherDay(d2, -5.1, 0.4, PARTLY)), r.days)
        assertEquals(10_800, r.utcOffsetSec); assertEquals(at, r.fetchedAtMs)
        assertEquals(r, WeatherProvider.OPEN_METEO.parse(res("open-meteo.json"), at))
    }
    @Test fun missingCurrentThrows() {
        assertThrows(WeatherParseException::class.java) { OpenMeteoParser.parse("{}", 0) }
        assertThrows(WeatherParseException::class.java) { OpenMeteoParser.parse("not json", 0) }
    }
    @Test fun missingHourlyIsEmpty() {
        val r = OpenMeteoParser.parse("""{"utc_offset_seconds":0,"current":{"temperature_2m":1.0,"weather_code":0,"is_day":0}}""", 0)
        assertEquals(WeatherNow(1.0, CLEAR, false), r.now); assertTrue(r.hours.isEmpty()); assertTrue(r.days.isEmpty())
    }
    @Test fun codeTable() {
        val m = mapOf(
            0 to CLEAR, 1 to PARTLY, 2 to PARTLY, 3 to CLOUDY, 45 to FOG, 48 to FOG,
            51 to DRIZZLE, 53 to DRIZZLE, 55 to DRIZZLE, 56 to SLEET, 57 to SLEET,
            61 to RAIN, 63 to RAIN, 65 to RAIN, 66 to SLEET, 67 to SLEET,
            71 to SNOW, 73 to SNOW, 75 to SNOW, 77 to SNOW, 79 to UNKNOWN,
            80 to SHOWERS, 81 to SHOWERS, 82 to SHOWERS, 83 to UNKNOWN, 85 to SNOW, 86 to SNOW,
            95 to THUNDER, 96 to THUNDER, 99 to THUNDER, 42 to UNKNOWN, -1 to UNKNOWN,
        )
        m.forEach { (code, cond) -> assertEquals("code $code", cond, wmoCond(code)) }
    }
    @Test fun unknownCodeInCurrent() {
        val r = OpenMeteoParser.parse(
            """{"utc_offset_seconds":0,"current":{"temperature_2m":1.0,"weather_code":42,"is_day":1}}""", 0)
        assertEquals(UNKNOWN, r.now.cond)
    }
    @Test fun missingOffsetThrows() {
        assertThrows(WeatherParseException::class.java) {
            OpenMeteoParser.parse("""{"current":{"temperature_2m":1.0,"weather_code":0}}""", 0)
        }
    }
    @Test fun missingIsDayDefaultsToDay() {
        val r = OpenMeteoParser.parse(
            """{"utc_offset_seconds":0,"current":{"temperature_2m":1.0,"weather_code":0}}""", 0)
        assertTrue(r.now.isDay)
    }
    @Test fun partialHourlyKeepsGoodEntries() {
        val body = """{"utc_offset_seconds":0,"current":{"temperature_2m":1.0,"weather_code":0,"is_day":1},
            "hourly":{"time":[10,20,30,40],"temperature_2m":[1.0,null,3.0],"weather_code":[0,1,null,3]}}"""
        val r = OpenMeteoParser.parse(body, 0)
        assertEquals(WeatherNow(1.0, CLEAR, true), r.now)
        assertEquals(listOf(WeatherHour(10, 1.0, CLEAR)), r.hours)
    }
    @Test fun missingArrayGivesEmptyListButKeepsCurrent() {
        val body = """{"utc_offset_seconds":0,"current":{"temperature_2m":1.0,"weather_code":0,"is_day":1},
            "hourly":{"time":[10],"temperature_2m":[1.0]},
            "daily":{"time":[0],"temperature_2m_max":[1.0],"temperature_2m_min":[0.0]}}"""
        val r = OpenMeteoParser.parse(body, 0)
        assertEquals(1.0, r.now.tempC, 0.0)
        assertTrue(r.hours.isEmpty()); assertTrue(r.days.isEmpty())
    }
    @Test fun partialDailySkipsNulls() {
        val body = """{"utc_offset_seconds":0,"current":{"temperature_2m":1.0,"weather_code":0,"is_day":1},
            "daily":{"time":[1796083200,1796169600],"weather_code":[1,2],"temperature_2m_max":[null,2.0],"temperature_2m_min":[0.0,1.0]}}"""
        assertEquals(listOf(WeatherDay(d2, 1.0, 2.0, PARTLY)), OpenMeteoParser.parse(body, 0).days)
    }
    @Test fun dailyDateWithNegativeOffset() {
        // local midnight of 2026-12-01 at UTC-5 is 05:00Z
        val body = """{"utc_offset_seconds":-18000,"current":{"temperature_2m":1.0,"weather_code":0,"is_day":1},
            "daily":{"time":[1796101200],"weather_code":[0],"temperature_2m_max":[2.0],"temperature_2m_min":[0.0]}}"""
        assertEquals(d1, OpenMeteoParser.parse(body, 0).days.single().date)
    }
    @Test fun urlRejectsBadCoordinates() {
        listOf(Double.NaN to 0.0, 91.0 to 0.0, 0.0 to 181.0, 0.0 to Double.POSITIVE_INFINITY).forEach { (a, b) ->
            assertThrows(IllegalArgumentException::class.java) { WeatherUrls.openMeteo(a, b) }
        }
    }
    @Test fun urlRoundsCoordinates() {
        val om = WeatherUrls.openMeteo(55.7558, 37.6173)
        assertTrue(om, om.startsWith("https://api.open-meteo.com/v1/forecast?latitude=55.76&longitude=37.62&"))
        assertTrue(om, om.contains("forecast_days=6") && om.contains("timeformat=unixtime") && om.contains("timezone=auto"))
        assertEquals(om, WeatherProvider.OPEN_METEO.url(55.7558, 37.6173))
        assertEquals("0.00", coordText(-0.004))
    }
    @Test fun temps() = assertEquals(listOf("0°", "−4°", "13°", "−2°"), listOf(-0.4, -3.6, 12.5, -2.5).map(::tempText))
}
