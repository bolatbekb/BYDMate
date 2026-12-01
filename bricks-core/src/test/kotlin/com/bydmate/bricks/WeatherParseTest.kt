package com.bydmate.bricks

import com.bydmate.bricks.WeatherCond.*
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
        assertEquals(listOf(CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, SLEET, RAIN, SLEET, SNOW, SHOWERS, SNOW, THUNDER, UNKNOWN),
            listOf(0, 2, 3, 45, 53, 56, 63, 67, 73, 81, 86, 95, 42).map(::wmoCond))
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
