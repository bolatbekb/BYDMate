package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test fun stormNowOnly() {
        val r = rep(now(WeatherCond.THUNDER), listOf(h(0), h(1)))
        assertEquals(WxAlert.Storm(nowSec + 3600), wxAlert(r, nowMs))
        // mid-hour: end of the current hour
        assertEquals(WxAlert.Storm(nowSec + 3600), wxAlert(r, nowMs + 1_800_000))
    }

    @Test fun stormOutsideWindowIgnored() {
        val r = rep(now(), listOf(h(7, WeatherCond.THUNDER)))
        assertNull(wxAlert(r, nowMs))
    }

    @Test fun stormWithHail() {
        assertEquals(WxAlert.Storm(nowSec + 3600), wxAlert(rep(now(WeatherCond.THUNDER_HAIL)), nowMs))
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
        val storm = rep(now(WeatherCond.THUNDER, temp = -20.0, gust = 15.0))
        assertEquals(WxAlert.Storm(nowSec + 3600), wxAlert(storm, nowMs))
        assertEquals(WxAlert.Frost, wxAlert(rep(now(temp = -20.0, gust = 15.0)), nowMs))
    }

    @Test fun noneWhenCalm() {
        assertNull(wxAlert(rep(now(), listOf(h(1), h(2))), nowMs))
    }

    @Test fun arrangementBySize() {
        val want = mapOf(
            BrickSize.L to WxArrangement.FULL, BrickSize.C4x4 to WxArrangement.FULL, BrickSize.M to WxArrangement.FULL,
            BrickSize.C3x4 to WxArrangement.TALL_HOURS, BrickSize.C3x3 to WxArrangement.TALL,
            BrickSize.C4x2 to WxArrangement.MAIN_PANEL, BrickSize.S to WxArrangement.COMPACT,
            BrickSize.C3x1 to WxArrangement.ROW, BrickSize.C2x1 to WxArrangement.ROW,
            BrickSize.C1x1 to WxArrangement.TINY,
        )
        assertEquals(BrickSize.entries.toSet(), want.keys)
        want.forEach { (s, a) -> assertEquals(s.name, a, wxArrangement(s)) }
    }

    @Test fun graphiteArrangementByAspect() {
        assertEquals(WxArrangement.WIDE, graphiteArrangement(1166f, 404f))
        assertEquals(WxArrangement.FULL, graphiteArrangement(575f, 404f))
        assertEquals(WxArrangement.WIDE, graphiteArrangement(800f, 400f))
    }
}
