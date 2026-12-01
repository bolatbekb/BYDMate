package com.bydmate.app.fork.bricks.data

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class WeekStartTest {
    private val berlin = ZoneId.of("Europe/Berlin")

    private fun ms(s: String) = ZonedDateTime.parse(s).toInstant().toEpochMilli()

    @Test fun localMidnightSixDaysBack() {
        // Mon 2026-03-30 10:00 +02:00 -> Tue 2026-03-24 00:00 +01:00 (the clocks moved on 03-29: 5 days 23 h of wall time)
        assertEquals(ms("2026-03-24T00:00:00+01:00[Europe/Berlin]"), weekStartMs(ms("2026-03-30T10:00:00+02:00[Europe/Berlin]"), berlin))
    }

    @Test fun midnightBoundary() {
        val start = ms("2026-03-24T00:00:00+01:00[Europe/Berlin]")
        assertEquals(start, weekStartMs(ms("2026-03-30T00:00:00+02:00[Europe/Berlin]"), berlin))
        assertEquals(start, weekStartMs(ms("2026-03-30T23:59:59+02:00[Europe/Berlin]"), berlin))
        // one second before midnight is still the previous day's week
        assertEquals(ms("2026-03-23T00:00:00+01:00[Europe/Berlin]"), weekStartMs(ms("2026-03-29T23:59:59+02:00[Europe/Berlin]"), berlin))
    }

    @Test fun fallBackWeek() {
        // clocks went back on 2026-10-25: the week is 7 days 1 h long
        assertEquals(ms("2026-10-21T00:00:00+02:00[Europe/Berlin]"), weekStartMs(ms("2026-10-27T05:00:00+01:00[Europe/Berlin]"), berlin))
    }
}
