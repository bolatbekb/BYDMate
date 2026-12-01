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
    private fun near(e: LocalTime, a: LocalTime) = assertTrue("$e vs $a", abs(Duration.between(e, a).toMinutes()) <= 3)
}
