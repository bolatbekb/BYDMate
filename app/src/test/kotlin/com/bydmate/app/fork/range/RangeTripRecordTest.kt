package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class RangeTripRecordTest {
    private val start = RangeComparison(RealRange(36, 458, 494), RealRange(36, 640, 676), RealRange(78, 938, 1016))
    private val raw = ConsumptionModel(kwhPerKm = 0.385, lPerKm = 0.144, lPerKmB = 0.103)

    @Test fun factFromTripReadings() {
        val f = TripFact.of(km = 20.0, fuelL = 3.0, hevKm = 15.0, socStart = 50, socEnd = 60, capacityKwh = 40.0)
        assertEquals(10, f.dsoc)
        assertEquals(4.0, f.dkwh!!, 1e-9)
        assertEquals(5.0, f.evKm!!, 1e-9)
        val u = TripFact.of(km = 20.0, fuelL = null, hevKm = null, socStart = null, socEnd = 60, capacityKwh = 40.0)
        assertNull(u.dsoc)
        assertNull(u.dkwh)
        assertNull(u.evKm)
    }

    @Test fun factLogFields() {
        val f = TripFact.of(20.0, 3.0, 15.0, 50, 60, 40.0)
        val line = RangeTripRecord.factFields(f).joinToString(" ") { (k, v) -> "$k=${v ?: "-"}" }
        assertEquals("| fact km=20.0 fuel=3.0 dsoc=10 dkwh=4.0 ev_km=5.0 hev_km=15.0", line)
    }

    @Test fun csvRowFormat() {
        val f = TripFact.of(20.0, 3.0, 15.0, 50, 60, 40.0)
        assertEquals(
            "1700000000000,458,494,640,676,938,1016,0.1440,0.1030,0.3850,20.00,3.00,10,4.00,15.00",
            RangeTripRecord.csvRow(1_700_000_000_000L, start, raw, f),
        )
    }

    @Test fun csvRowUnknownsAreEmpty() {
        val f = TripFact(null, null, null, null, null)
        assertEquals("5,,,,,,,,,,,,,,", RangeTripRecord.csvRow(5L, null, ConsumptionModel(), f))
    }

    @Test fun headerHas15Columns() {
        assertEquals(15, RangeTripRecord.CSV_HEADER.split(",").size)
    }

    @Test fun appendAddsHeaderOnce() {
        val first = RangeTripRecord.appended(emptyList(), "1")
        assertEquals(listOf(RangeTripRecord.CSV_HEADER, "1"), first)
        assertEquals(listOf(RangeTripRecord.CSV_HEADER, "1", "2"), RangeTripRecord.appended(first, "2"))
    }

    @Test fun appendTrimsToNewestRows() {
        val existing = listOf(RangeTripRecord.CSV_HEADER) + (1..5).map { it.toString() }
        assertEquals(listOf(RangeTripRecord.CSV_HEADER, "4", "5", "6"), RangeTripRecord.appended(existing, "6", keep = 3))
    }

    @Test fun startMemoRoundTrip() {
        val s = RangeTripStart(123L, 55, start)
        assertEquals(s, RangeTripRecord.decodeStart(RangeTripRecord.encodeStart(s)))
        val unknown = RangeTripStart(9L, null, RangeComparison(RealRange(null, null, null), start.b, start.car))
        assertEquals(unknown, RangeTripRecord.decodeStart(RangeTripRecord.encodeStart(unknown)))
    }

    @Test fun startMemoMalformed() {
        assertNull(RangeTripRecord.decodeStart(null))
        assertNull(RangeTripRecord.decodeStart("x;1"))
        assertNull(RangeTripRecord.decodeStart("x;1;2;3;4;5;6;7;8;9;10"))
    }

    /** A trip closed at the next wake (sleep, boot, gap) must not take the morning soc as its end. */
    @Test fun endReadingFreshness() {
        assertTrue(RangeTripRecord.endReadingFresh(readingAtMs = 1_000_000L, lastSeenMs = 1_000_000L - 60_000L))
        assertTrue(RangeTripRecord.endReadingFresh(readingAtMs = 1_000_000L, lastSeenMs = 1_000_000L - 120_000L))
        assertFalse(RangeTripRecord.endReadingFresh(readingAtMs = 1_000_000L, lastSeenMs = 1_000_000L - 120_001L))
        assertFalse(RangeTripRecord.endReadingFresh(readingAtMs = 40_000_000L, lastSeenMs = 1_000_000L))
        assertFalse(RangeTripRecord.endReadingFresh(readingAtMs = 0L, lastSeenMs = 1_000_000L))
        assertFalse(RangeTripRecord.endReadingFresh(readingAtMs = 1_000_000L, lastSeenMs = null))
    }

    @Test fun lateFactHasNoBatteryDelta() {
        val f = TripFact.of(20.0, 3.0, 15.0, 50, null, 40.0)
        val line = (RangeTripRecord.factFields(f) + RangeTripRecord.lateFields(late = true))
            .joinToString(" ") { (k, v) -> "$k=${v ?: "-"}" }
        assertEquals("| fact km=20.0 fuel=3.0 dsoc=- dkwh=- ev_km=5.0 hev_km=15.0 late=1", line)
        assertEquals(emptyList<Pair<String, Any?>>(), RangeTripRecord.lateFields(late = false))
    }
}
