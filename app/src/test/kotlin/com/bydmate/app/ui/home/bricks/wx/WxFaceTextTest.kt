package com.bydmate.app.ui.home.bricks.wx

import com.bydmate.app.R
import com.bydmate.bricks.UvLevel
import com.bydmate.bricks.WeatherCond
import com.bydmate.bricks.WeatherHour
import com.bydmate.bricks.WeatherNow
import com.bydmate.bricks.WeatherReport
import com.bydmate.bricks.WxAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The face's word choices: chip text, the small lines' order, the chip of a stale report. */
class WxFaceTextTest {
    private val day = 86_400L
    private val midnight = 20_000L * day // 00:00 UTC
    private fun report(now: WeatherNow = WeatherNow(10.0, WeatherCond.CLEAR, true), hours: List<WeatherHour> = emptyList(), offset: Int = 0) =
        WeatherReport(now, hours, emptyList(), offset, midnight * 1000)

    @Test fun stormUntilIsTheLocalHourAtThePlace() {
        val r = report(offset = 3 * 3600)
        val a = WxAlert.Storm(midnight + 12 * 3600) // 12:00 UTC = 15:00 at UTC+3
        assertEquals(WxRes(R.string.bricks_wx_storm_until, listOf(WxHourArg(15, true))), wxAlertText(a, r, true))
        assertEquals(WxRes(R.string.bricks_wx_storm_until, listOf(WxHourArg(15, false))), wxAlertText(a, r, false))
    }

    @Test fun everyAlertHasItsText() {
        val r = report()
        assertEquals(WxRes(R.string.bricks_wx_ice), wxAlertText(WxAlert.Ice, r, true))
        assertEquals(WxRes(R.string.bricks_wx_frost), wxAlertText(WxAlert.Frost, r, true))
        assertEquals(WxRes(R.string.bricks_wx_precip, listOf(60)), wxAlertText(WxAlert.Precip(60), r, true))
        assertEquals(WxRes(R.string.bricks_wx_gusts, listOf(12)), wxAlertText(WxAlert.Gusts(12), r, true))
        assertEquals(
            WxRes(R.string.bricks_wx_uv, listOf(9, WxRes(R.string.bricks_wx_uv_very_high))),
            wxAlertText(WxAlert.Uv(9, UvLevel.VERY_HIGH), r, true),
        )
        assertEquals(
            listOf(R.string.bricks_wx_uv_moderate, R.string.bricks_wx_uv_high, R.string.bricks_wx_uv_very_high, R.string.bricks_wx_uv_extreme),
            UvLevel.entries.map(::uvNameRes),
        )
    }

    private fun face(stale: Boolean, noPlace: Boolean, feels: Double? = 7.0) =
        WxFaceData(report(WeatherNow(10.0, WeatherCond.CLEAR, true, feelsC = feels)), midnight * 1000, true, stale, noPlace)

    @Test fun statusLinesComeBeforeFeelsLike() {
        assertEquals(listOf(WxNote.NO_PLACE, WxNote.UPDATED), wxNotes(face(stale = true, noPlace = true), 2, feels = true))
        assertEquals(listOf(WxNote.UPDATED), wxNotes(face(stale = true, noPlace = false), 2, feels = true))
        assertEquals(listOf(WxNote.NO_PLACE), wxNotes(face(stale = false, noPlace = true), 2, feels = true))
        assertEquals(listOf(WxNote.FEELS), wxNotes(face(stale = false, noPlace = false), 2, feels = true))
    }

    @Test fun oneLineAtMostOnTheSmallSizes() {
        // MAIN_PANEL (4×2): one line, the status first
        assertEquals(listOf(WxNote.NO_PLACE), wxNotes(face(stale = true, noPlace = true), 1, feels = true))
        assertEquals(listOf(WxNote.UPDATED), wxNotes(face(stale = true, noPlace = false), 1, feels = true))
        assertEquals(listOf(WxNote.FEELS), wxNotes(face(stale = false, noPlace = false), 1, feels = true))
        // COMPACT (S): only a status, never «ощущается»
        assertEquals(emptyList<WxNote>(), wxNotes(face(stale = false, noPlace = false), 1, feels = false))
        assertEquals(listOf(WxNote.UPDATED), wxNotes(face(stale = true, noPlace = false), 1, feels = false))
    }

    @Test fun noFeelsLineWithoutTheValue() =
        assertEquals(emptyList<WxNote>(), wxNotes(face(stale = false, noPlace = false, feels = null), 2, feels = true))

    @Test fun noChipWithoutANow() {
        val thunder = WeatherHour(midnight, 20.0, WeatherCond.THUNDER)
        val r = report(hours = listOf(thunder))
        assertEquals(WxAlert.Storm(midnight + 3600), wxFaceAlert(WxFaceData(r, midnight * 1000, true, false, false)))
        assertNull(wxFaceAlert(WxFaceData(r, midnight * 1000, true, true, false, at = null)))
    }

    @Test fun staleChipFollowsTheHourNotTheOldNow() {
        // yesterday's sunny noon (UV 7) kept for the night: the chip goes by the night hour
        val old = WeatherNow(25.0, WeatherCond.CLEAR, true, uv = 7.0)
        val night = WeatherHour(midnight, 12.0, WeatherCond.CLEAR, isDay = false)
        val r = report(old, listOf(night))
        val d = WxFaceData(r, midnight * 1000 + 600_000, true, true, false, at = WeatherNow(12.0, WeatherCond.CLEAR, false))
        assertNull(wxFaceAlert(d))
        assertEquals(12.0, d.now.tempC, 0.0)
    }
}
