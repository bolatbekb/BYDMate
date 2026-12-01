package com.bydmate.bricks

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockTest {
    @Test fun twelveHourEdges() {
        assertEquals(ClockParts("12", "30", false), clockParts(0, 30, false))
        assertEquals(ClockParts("12", "00", true), clockParts(12, 0, false))
        assertEquals(ClockParts("1", "05", true), clockParts(13, 5, false))
        assertEquals(ClockParts("11", "59", true), clockParts(23, 59, false))
    }
    @Test fun twentyFourHour() {
        assertEquals(ClockParts("07", "05", null), clockParts(7, 5, true))
        assertEquals(ClockParts("00", "00", null), clockParts(0, 0, true))
    }
    @Test fun styleFromExtra() {
        assertEquals(ClockStyle.LINE, ClockStyle.of(emptyMap()))
        assertEquals(ClockStyle.ANALOG, ClockStyle.of(mapOf("style" to "analog")))
        assertEquals(ClockStyle.LINE, ClockStyle.of(mapOf("style" to "zzz")))
        assertEquals(listOf(false, false, true, true, false), ClockStyle.entries.map { it.analog })
    }
    @Test fun showBySize() {
        assertEquals(ClockShow(false, false, false), clockShow(BrickSize.C1x1))
        assertEquals(ClockShow(true, false, false), clockShow(BrickSize.C2x1))
        assertEquals(ClockShow(true, false, false), clockShow(BrickSize.C3x1))
        listOf(BrickSize.S, BrickSize.C4x2, BrickSize.C3x3, BrickSize.M, BrickSize.C3x4, BrickSize.C4x4, BrickSize.L)
            .forEach { assertEquals(it.name, ClockShow(true, true, true), clockShow(it)) }
    }
    @Test fun moscowSolstice() {
        val t = Sun.times(55.7558, 37.6173, LocalDate.of(2026, 6, 21), ZoneId.of("Europe/Moscow"))
        near(LocalTime.of(3, 44), t.sunrise!!); near(LocalTime.of(21, 18), t.sunset!!); assertNull(t.polar)
    }
    @Test fun equatorEquinox() {
        val t = Sun.times(0.0, 0.0, LocalDate.of(2026, 3, 20), ZoneOffset.UTC)
        near(LocalTime.of(6, 4), t.sunrise!!); near(LocalTime.of(18, 11), t.sunset!!)
    }
    @Test fun polarDayAndNight() {
        assertEquals(SunTimes(null, null, Polar.DAY), Sun.times(68.97, 33.08, LocalDate.of(2026, 6, 21), ZoneId.of("Europe/Moscow")))
        assertEquals(SunTimes(null, null, Polar.NIGHT), Sun.times(68.97, 33.08, LocalDate.of(2026, 12, 21), ZoneId.of("Europe/Moscow")))
    }
    @Test fun sydneySouthernSummer() {
        val t = Sun.times(-33.8688, 151.2093, LocalDate.of(2026, 12, 21), ZoneId.of("Australia/Sydney"))
        near(LocalTime.of(5, 40), t.sunrise!!); near(LocalTime.of(20, 5), t.sunset!!); assertNull(t.polar)
    }
    @Test fun vladivostokWinter() {
        val t = Sun.times(43.1155, 131.8855, LocalDate.of(2026, 12, 21), ZoneId.of("Asia/Vladivostok"))
        near(LocalTime.of(8, 40), t.sunrise!!); near(LocalTime.of(17, 39), t.sunset!!); assertNull(t.polar)
    }
    @Test fun badCoordinatesGiveNothing() {
        val d = LocalDate.of(2026, 6, 21); val z = ZoneOffset.UTC; val none = SunTimes(null, null, null)
        listOf(Double.NaN to 0.0, 0.0 to Double.NaN, Double.POSITIVE_INFINITY to 0.0, 0.0 to Double.NEGATIVE_INFINITY,
            91.0 to 0.0, -91.0 to 0.0, 0.0 to 181.0, 0.0 to -181.0)
            .forEach { (la, lo) -> assertEquals("$la,$lo", none, Sun.times(la, lo, d, z)) }
    }
    @Test fun padsWithAsciiDigitsInAnyLocale() {
        val saved = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ar-EG-u-nu-arab"))
            assertEquals(ClockParts("07", "05", null), clockParts(7, 5, true))
            assertEquals(ClockParts("1", "05", true), clockParts(13, 5, false))
        } finally { java.util.Locale.setDefault(saved) }
    }
    private fun near(e: LocalTime, a: LocalTime) = assertTrue("$e vs $a", abs(Duration.between(e, a).toMinutes()) <= 3)
}
