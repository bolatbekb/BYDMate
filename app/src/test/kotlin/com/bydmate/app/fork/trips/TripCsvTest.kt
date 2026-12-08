package com.bydmate.app.fork.trips

import com.bydmate.app.data.local.entity.TripEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.TimeZone

class TripCsvTest {
    private val fmt = TripCsv.timeFormat().apply { timeZone = TimeZone.getTimeZone("UTC") }

    @Test fun headerCarriesNoGpsOrCarId() {
        val h = TripCsv.header()
        assertFalse("нет координат", h.contains("lat") || h.contains("lon"))
        assertFalse("нет id машины", h.contains("byd"))
        assertEquals("start", h.substringBefore(";"))
        assertEquals("source", h.substringAfterLast(";"))
    }

    @Test fun lineFormatsDecimalCommaNullsAndTime() {
        val t = TripEntity(
            startTs = 0L, endTs = null, distanceKm = 12.5, kwhConsumed = 2.4, hevKm = 3.0,
            socStart = 80, exteriorTemp = -7, source = "live",
        )
        val c = TripCsv.line(t, fmt).split(";")
        assertEquals("1970-01-01 00:00:00", c[0]) // start, UTC
        assertEquals("", c[1])                      // end = null
        assertEquals("12,5", c[2])                  // distance_km, decimal comma
        assertEquals("2,4", c[3])                   // kwh
        assertEquals("3,0", c[5])                   // hev_km
        assertEquals("80", c[6])                    // soc_start
        assertEquals("-7", c[10])                   // ext_temp_start
        assertEquals("", c[7])                      // soc_end = null
        assertEquals("live", c.last())              // source
    }

    @Test fun fileNameHasTripsPrefixAndCsv() {
        val name = TripCsv.fileName(0L)
        assertEquals(true, name.startsWith("bydmate-trips-"))
        assertEquals(true, name.endsWith(".csv"))
    }
}
