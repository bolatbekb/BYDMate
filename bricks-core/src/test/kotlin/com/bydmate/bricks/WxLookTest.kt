package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class WxLookTest {
    private val nowSec = 1_000_000L * 3600 // on the hour
    private val nowMs = nowSec * 1000

    @Suppress("LongParameterList")
    private fun now(
        cond: WeatherCond = WeatherCond.CLEAR, temp: Double = 10.0, isDay: Boolean = true,
        gust: Double? = null, uv: Double? = null, pp: Int? = null,
    ) = WeatherNow(temp, cond, isDay, gustMs = gust, uv = uv, precipProb = pp)

    private fun h(offset: Int, cond: WeatherCond = WeatherCond.CLEAR, pp: Int? = null) =
        WeatherHour(nowSec + offset * 3600L, 10.0, cond, precipProb = pp)

    private fun rep(n: WeatherNow, hours: List<WeatherHour> = emptyList()) = WeatherReport(n, hours, emptyList(), 0, 0)

    @Test fun moodTable() {
        val day = mapOf(
            WeatherCond.CLEAR to WxMood.SUN, WeatherCond.PARTLY to WxMood.PARTLY_DAY,
            WeatherCond.CLOUDY to WxMood.OVERCAST, WeatherCond.FOG to WxMood.OVERCAST,
            WeatherCond.DRIZZLE to WxMood.RAIN, WeatherCond.RAIN to WxMood.RAIN, WeatherCond.SHOWERS to WxMood.RAIN,
            WeatherCond.THUNDER to WxMood.STORM, WeatherCond.THUNDER_HAIL to WxMood.STORM,
            WeatherCond.SNOW to WxMood.SNOW, WeatherCond.SLEET to WxMood.SNOW, WeatherCond.UNKNOWN to WxMood.NONE,
        )
        assertEquals(WeatherCond.entries.toSet(), day.keys)
        day.forEach { (c, m) -> assertEquals(c.name, m, wxMood(c, true)) }
        WeatherCond.entries.forEach { c ->
            val want = when (c) {
                WeatherCond.CLEAR -> WxMood.CLEAR_NIGHT
                WeatherCond.PARTLY -> WxMood.CLOUDY_NIGHT
                else -> day.getValue(c)
            }
            assertEquals(c.name, want, wxMood(c, false))
        }
    }

    @Test fun artTable() {
        val day = mapOf(
            WeatherCond.CLEAR to WxArt.SUN, WeatherCond.PARTLY to WxArt.PARTLY, WeatherCond.CLOUDY to WxArt.CLOUD,
            WeatherCond.UNKNOWN to WxArt.CLOUD, WeatherCond.FOG to WxArt.FOG, WeatherCond.DRIZZLE to WxArt.DRIZZLE,
            WeatherCond.RAIN to WxArt.RAIN, WeatherCond.SHOWERS to WxArt.SHOWERS, WeatherCond.THUNDER to WxArt.STORM,
            WeatherCond.THUNDER_HAIL to WxArt.STORM_HAIL, WeatherCond.SNOW to WxArt.SNOW, WeatherCond.SLEET to WxArt.SLEET,
        )
        assertEquals(WeatherCond.entries.toSet(), day.keys)
        day.forEach { (c, a) -> assertEquals(c.name, a, wxArt(c, true)) }
        WeatherCond.entries.forEach { c ->
            val want = when (c) {
                WeatherCond.CLEAR -> WxArt.MOON
                WeatherCond.PARTLY -> WxArt.MOON_CLOUD
                else -> day.getValue(c)
            }
            assertEquals(c.name, want, wxArt(c, false))
        }
    }

    @Test fun artByWmoCode() {
        val want = mapOf(
            56 to WxArt.SLEET, 57 to WxArt.SLEET, 66 to WxArt.SLEET, 67 to WxArt.SLEET,
            80 to WxArt.SHOWERS, 81 to WxArt.SHOWERS, 82 to WxArt.SHOWERS,
            95 to WxArt.STORM, 96 to WxArt.STORM_HAIL, 99 to WxArt.STORM_HAIL,
        )
        want.forEach { (code, a) ->
            assertEquals("$code day", a, wxArt(wmoCond(code), true))
            assertEquals("$code night", a, wxArt(wmoCond(code), false))
        }
    }

    @Test fun everyArtIsDrawnBySomeCondition() {
        val drawn = WeatherCond.entries.flatMap { listOf(wxArt(it, true), wxArt(it, false)) }.toSet()
        assertEquals(WxArt.entries.toSet(), drawn)
    }

    @Test fun uvBands() {
        assertNull(uvLevel(2))
        assertEquals(UvLevel.MODERATE, uvLevel(3))
        assertEquals(UvLevel.MODERATE, uvLevel(5))
        assertEquals(UvLevel.HIGH, uvLevel(6))
        assertEquals(UvLevel.HIGH, uvLevel(7))
        assertEquals(UvLevel.VERY_HIGH, uvLevel(8))
        assertEquals(UvLevel.VERY_HIGH, uvLevel(10))
        assertEquals(UvLevel.EXTREME, uvLevel(11))
    }

    @Test fun stormUntilEndOfRun() {
        val r = rep(now(), listOf(h(0), h(1, WeatherCond.THUNDER), h(2, WeatherCond.THUNDER), h(3)))
        assertEquals(WxAlert.Storm(nowSec + 2 * 3600 + 3600), wxAlert(r, nowMs))
    }

    @Test fun stormRunPastWindow() {
        val hours = (0..10).map { h(it, if (it in 5..8) WeatherCond.THUNDER else WeatherCond.CLEAR) }
        assertEquals(WxAlert.Storm(nowSec + 8 * 3600 + 3600), wxAlert(rep(now(), hours), nowMs))
    }

    @Test fun stormNowOnlyHasNoEndSoNoChip() {
        // no storm hour in the window: no «until» to show, so no storm chip (never an invented end)
        val r = rep(now(WeatherCond.THUNDER), listOf(h(0), h(1)))
        assertNull(wxAlert(r, nowMs))
        assertNull(wxAlert(r, nowMs + 1_800_000))
        assertNull(wxAlert(rep(now(WeatherCond.THUNDER)), nowMs))
    }

    @Test fun stormNowWithItsHour() {
        val r = rep(now(WeatherCond.THUNDER), listOf(h(0, WeatherCond.THUNDER), h(1)))
        assertEquals(WxAlert.Storm(nowSec + 3600), wxAlert(r, nowMs + 1_800_000))
    }

    @Test fun stormWindowEdges() {
        // starts exactly at the window's end (now + 6 h): in
        assertEquals(WxAlert.Storm(nowSec + 7 * 3600), wxAlert(rep(now(), listOf(h(6, WeatherCond.THUNDER))), nowMs))
        // one second later the window no longer reaches it
        assertNull(wxAlert(rep(now(), listOf(h(6, WeatherCond.THUNDER))), nowMs - 1_000))
        // an hour that ended exactly now: out; the one still running: in
        assertNull(wxAlert(rep(now(), listOf(h(-1, WeatherCond.THUNDER))), nowMs))
        assertEquals(WxAlert.Storm(nowSec + 3600), wxAlert(rep(now(), listOf(h(0, WeatherCond.THUNDER))), nowMs + 3_599_000))
    }

    @Test fun stormOutsideWindowIgnored() {
        val r = rep(now(), listOf(h(7, WeatherCond.THUNDER)))
        assertNull(wxAlert(r, nowMs))
    }

    @Test fun stormWithHail() {
        assertNull(wxAlert(rep(now(WeatherCond.THUNDER_HAIL)), nowMs))
        val r = rep(now(), listOf(h(0), h(1, WeatherCond.THUNDER_HAIL), h(2, WeatherCond.THUNDER), h(3)))
        assertEquals(WxAlert.Storm(nowSec + 3 * 3600), wxAlert(r, nowMs))
        assertNull(wxAlert(rep(now(), listOf(h(7, WeatherCond.THUNDER_HAIL))), nowMs))
    }

    @Test fun iceFromSleetHour() {
        assertEquals(WxAlert.Ice, wxAlert(rep(now(), listOf(h(3, WeatherCond.SLEET))), nowMs))
        assertEquals(WxAlert.Ice, wxAlert(rep(now(WeatherCond.SLEET)), nowMs))
    }

    @Test fun frostAtMinus15() {
        assertEquals(WxAlert.Frost, wxAlert(rep(now(temp = -15.0)), nowMs))
        assertNull(wxAlert(rep(now(temp = -14.9)), nowMs))
    }

    @Test fun precipMaxIn3h() {
        val r = rep(now(pp = 20), listOf(h(0), h(2, pp = 60), h(4, pp = 90)))
        assertEquals(WxAlert.Precip(60), wxAlert(r, nowMs))
        assertNull(wxAlert(rep(now(pp = 49), listOf(h(1, pp = 30))), nowMs))
    }

    @Test fun gustsAtTen() {
        assertEquals(WxAlert.Gusts(10), wxAlert(rep(now(gust = 9.6)), nowMs))
        assertEquals(WxAlert.Gusts(10), wxAlert(rep(now(gust = 9.5)), nowMs))
        assertNull(wxAlert(rep(now(gust = 9.4)), nowMs))
    }

    @Test fun uvOnlyByDay() {
        assertEquals(WxAlert.Uv(6, UvLevel.HIGH), wxAlert(rep(now(uv = 5.6)), nowMs))
        assertNull(wxAlert(rep(now(uv = 5.6, isDay = false)), nowMs))
        assertNull(wxAlert(rep(now(uv = 2.4)), nowMs))
    }

    @Test fun priority() {
        val storm = rep(now(WeatherCond.THUNDER, temp = -20.0, gust = 15.0), listOf(h(0, WeatherCond.THUNDER)))
        assertEquals(WxAlert.Storm(nowSec + 3600), wxAlert(storm, nowMs))
        assertEquals(WxAlert.Frost, wxAlert(rep(now(temp = -20.0, gust = 15.0)), nowMs))
    }

    @Test fun noneWhenCalm() {
        assertNull(wxAlert(rep(now(), listOf(h(1), h(2))), nowMs))
    }

    @Test fun arrangementBySize() {
        val want = mapOf(
            BrickSize.C12x6 to WxArrangement.FULL, BrickSize.C6x6 to WxArrangement.FULL, BrickSize.C4x6 to WxArrangement.FULL, BrickSize.C5x6 to WxArrangement.FULL, BrickSize.C7x6 to WxArrangement.FULL, BrickSize.C8x6 to WxArrangement.FULL, BrickSize.L to WxArrangement.FULL, BrickSize.C4x4 to WxArrangement.FULL,
            BrickSize.M to WxArrangement.FULL,
            BrickSize.C3x4 to WxArrangement.TALL_HOURS, BrickSize.C3x3 to WxArrangement.TALL,
            BrickSize.C4x2 to WxArrangement.MAIN_PANEL, BrickSize.S to WxArrangement.COMPACT,
            BrickSize.C3x1 to WxArrangement.ROW, BrickSize.C5x1 to WxArrangement.ROW, BrickSize.C2x1 to WxArrangement.ROW,
            BrickSize.C1x1 to WxArrangement.TINY, BrickSize.C1x2 to WxArrangement.ROW,
        )
        assertEquals(BrickSize.entries.toSet(), want.keys)
        want.forEach { (s, a) -> assertEquals(s.name, a, wxArrangement(s)) }
    }

    @Test fun graphiteArrangementByAspect() {
        // the Graphite home's centre slot: always 846 × 404 design px (2.09:1), narrower than WIDE's 628 × 258
        assertEquals(WxArrangement.FULL, graphiteArrangement(846f, 404f))
        assertEquals(WxArrangement.FULL, graphiteArrangement(423f, 202f))
        assertEquals(WxArrangement.WIDE, graphiteArrangement(1166f, 404f))
        assertEquals(WxArrangement.FULL, graphiteArrangement(575f, 404f))
        assertEquals(WxArrangement.WIDE, graphiteArrangement(628f, 258f))
        assertEquals(WxArrangement.FULL, graphiteArrangement(627f, 258f))
    }

    // ---- «now» of a stale report ----

    private val staleMs = 2_400_000L

    /** Fetched yesterday 14:00 UTC+3 (sunny, UV 6, windy); hours from then on, `is_day` per [isDay]. */
    private fun yesterday(isDay: (Int) -> Boolean?): WeatherReport {
        val fetched = nowSec - 12 * 3600 // nowSec is 02:00 local below (offset chosen so)
        val n = WeatherNow(24.0, WeatherCond.CLEAR, true, feelsC = 25.0, humidity = 40, windMs = 3.0, gustMs = 12.0, uv = 6.0, precipProb = 0)
        val hours = (0..20).map { i ->
            val local = (14 + i) % 24
            WeatherHour(fetched + i * 3600L, 24.0 - i, if (i == 12) WeatherCond.PARTLY else WeatherCond.CLEAR, isDay(local), i * 2)
        }
        return WeatherReport(n, hours, emptyList(), offsetFor(fetched, 14), fetched * 1000)
    }

    /** The UTC offset that makes [epochSec] local hour [hour]. */
    private fun offsetFor(epochSec: Long, hour: Int): Int = (((hour * 3600L - Math.floorMod(epochSec, 86_400L)) % 86_400L + 86_400L) % 86_400L).toInt()

    @Test fun freshNowIsTheReportsOwn() {
        val r = yesterday { null }
        assertSame(r.now, wxNowAt(r, r.fetchedAtMs + staleMs, staleMs))
        assertSame(r.now, wxNowAt(r, r.fetchedAtMs - 60_000, staleMs)) // clock behind the fetch
    }

    @Test fun staleNowIsTheCoveringForecastHour() {
        val r = yesterday { it in 7..19 }
        val n = wxNowAt(r, nowMs + 1_800_000, staleMs)!!
        assertEquals(12.0, n.tempC, 0.0)
        assertEquals(WeatherCond.PARTLY, n.cond)
        assertFalse(n.isDay)
        assertEquals(24, n.precipProb)
        assertNull(n.feelsC); assertNull(n.windMs); assertNull(n.gustMs); assertNull(n.humidity); assertNull(n.uv)
    }

    @Test fun staleAtNightWithYesterdaysDayReport() {
        // no is_day in the forecast: local 02:00 is night by the day hours
        val r = yesterday { null }
        val n = wxNowAt(r, nowMs + 600_000, staleMs)!!
        assertFalse(n.isDay)
        assertEquals(WxArt.MOON_CLOUD, wxArt(n.cond, n.isDay))
        assertEquals(WxMood.CLOUDY_NIGHT, wxMood(n.cond, n.isDay))
        assertNull(wxAlert(r, nowMs + 600_000, n)) // no UV 6 at night, no old 12 m/s gusts
        // the report's own now would have said both
        assertEquals(WxAlert.Gusts(12), wxAlert(r, nowMs + 600_000))
    }

    @Test fun staleWithoutACoveringHourIsNull() {
        val r = yesterday { null }
        assertNull(wxNowAt(r, nowMs + 9 * 3600_000L, staleMs)) // past the last hour
        assertNull(wxNowAt(WeatherReport(r.now, emptyList(), emptyList(), 0, 0), nowMs, staleMs))
    }

    @Test fun hourDayFallsBackToLocalDayHours() {
        val r = WeatherReport(now(), emptyList(), emptyList(), offsetFor(nowSec, 0), 0)
        assertFalse(wxHourIsDay(r, WeatherHour(nowSec + 6 * 3600, 0.0, WeatherCond.CLEAR)))
        assertTrue(wxHourIsDay(r, WeatherHour(nowSec + 7 * 3600, 0.0, WeatherCond.CLEAR)))
        assertTrue(wxHourIsDay(r, WeatherHour(nowSec + 19 * 3600, 0.0, WeatherCond.CLEAR)))
        assertFalse(wxHourIsDay(r, WeatherHour(nowSec + 20 * 3600, 0.0, WeatherCond.CLEAR)))
        // its own is_day wins
        assertTrue(wxHourIsDay(r, WeatherHour(nowSec + 2 * 3600, 0.0, WeatherCond.CLEAR, isDay = true)))
        assertFalse(wxHourIsDay(r, WeatherHour(nowSec + 12 * 3600, 0.0, WeatherCond.CLEAR, isDay = false)))
    }
}
