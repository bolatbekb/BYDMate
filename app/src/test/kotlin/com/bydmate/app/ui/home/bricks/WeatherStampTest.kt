package com.bydmate.app.ui.home.bricks

import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherStampTest {
    private val zone = ZoneId.of("UTC")
    private fun ms(d: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, d, h, m, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun sameDayIsToday() {
        assertTrue(wxStamp(ms(2, 9, 0), ms(2, 10, 0), zone).today)
    }

    @Test fun acrossMidnightIsNotToday() {
        assertFalse(wxStamp(ms(1, 23, 50), ms(2, 0, 10), zone).today)
    }

    @Test fun todayShowsTimeOnly() {
        assertEquals("14:05", wxUpdatedText(wxStamp(ms(2, 14, 5), ms(2, 15, 0), zone), "14:05", Locale.ENGLISH))
    }

    @Test fun otherDayAddsDate() {
        val st = wxStamp(ms(1, 14, 5), ms(2, 15, 0), zone)
        assertEquals("1 Dec 14:05", wxUpdatedText(st, "14:05", Locale.ENGLISH))
    }
}
