package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class NewYearTest {
    private val zone = ZoneId.of("Asia/Almaty")
    private fun at(y: Int, mo: Int, d: Int, h: Int = 0, mi: Int = 0, s: Int = 0) =
        NewYear.at(LocalDateTime.of(y, mo, d, h, mi, s).atZone(zone).toInstant().toEpochMilli(), zone)

    @Test fun daysAndTimeToTheNextNewYear() {
        val c = at(2026, 12, 25, 22, 0, 0)
        assertEquals(2027, c.year)
        assertEquals(6, c.days)
        assertEquals(2, c.hours); assertEquals(0, c.minutes); assertEquals(0, c.seconds)
        assertFalse(c.happy || c.lastDay)
    }

    @Test fun theLastDayShowsTheClock() {
        val c = at(2026, 12, 31, 18, 17, 43)
        assertTrue(c.lastDay)
        assertEquals(5, c.hours); assertEquals(42, c.minutes); assertEquals(17, c.seconds)
    }

    @Test fun allOfTheFirstOfJanuaryIsHappy() {
        assertTrue(at(2027, 1, 1, 0, 0, 0).happy)
        assertTrue(at(2027, 1, 1, 23, 59, 59).happy)
    }

    @Test fun fromTheSecondItCountsToTheNextYear() {
        val c = at(2027, 1, 2, 0, 0, 0)
        assertEquals(2028, c.year)
        assertEquals(364, c.days)
        assertEquals(2029, at(2028, 6, 1).year)
    }

    @Test fun sizes() = assertEquals(
        listOf(BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1, BrickSize.S), BrickTypes.byId(BrickTypes.NEW_YEAR)!!.sizes,
    )
}
