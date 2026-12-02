package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.WeatherCond
import com.bydmate.bricks.WeatherIssue
import com.bydmate.bricks.WeatherNow
import com.bydmate.bricks.WeatherReport
import com.bydmate.bricks.WeatherSchedule
import com.bydmate.bricks.WeatherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** wxFaceData: what the «Погода» brick and the Graphite weather card show of a weather state. */
class WxFaceDataTest {
    private val fetched = 1_000_000L
    private val report = WeatherReport(WeatherNow(5.0, WeatherCond.RAIN, true), emptyList(), emptyList(), 0, fetched)

    @Test fun noStateOrNoReportIsNothing() {
        assertNull(wxFaceData(null, fetched, true))
        assertNull(wxFaceData(WeatherState(), fetched, true))
        assertNull(wxFaceData(WeatherState(issue = WeatherIssue.NO_PLACE), fetched, true))
    }

    @Test fun freshReportCarriesTimeAndClock() {
        val d = wxFaceData(WeatherState(report), fetched + 60_000L, false)!!
        assertSame(report, d.r)
        assertEquals(fetched + 60_000L, d.nowMs)
        assertFalse(d.is24)
        assertFalse(d.stale)
        assertFalse(d.noPlace)
    }

    @Test fun staleAfterTheSchedulesLimit() {
        assertFalse(wxFaceData(WeatherState(report), fetched + WeatherSchedule.STALE_MS, true)!!.stale)
        assertTrue(wxFaceData(WeatherState(report), fetched + WeatherSchedule.STALE_MS + 1, true)!!.stale)
    }

    @Test fun noPlaceOnlyFromItsIssue() {
        assertTrue(wxFaceData(WeatherState(report, WeatherIssue.NO_PLACE), fetched, true)!!.noPlace)
        assertFalse(wxFaceData(WeatherState(report, WeatherIssue.OFFLINE), fetched, true)!!.noPlace)
    }
}
