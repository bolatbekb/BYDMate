package com.bydmate.app.fork.bricks.weather

import com.bydmate.bricks.WeatherCity
import com.bydmate.bricks.WeatherCond
import com.bydmate.bricks.WeatherIssue
import com.bydmate.bricks.WeatherNow
import com.bydmate.bricks.WeatherParseException
import com.bydmate.bricks.WeatherQuery
import com.bydmate.bricks.WeatherReport
import com.bydmate.bricks.WeatherSchedule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BrickWeatherTest {
    private val auto = WeatherQuery(null)
    private val city = WeatherQuery(WeatherCity("Казань", 55.79, 49.12))
    private fun report(t: Double, at: Long) = WeatherReport(WeatherNow(t, WeatherCond.CLEAR, true), emptyList(), emptyList(), 0, at)

    private class Fake(var fail: Exception? = null) : WeatherSource {
        val calls = mutableListOf<Pair<Double, Double>>()
        override suspend fun fetch(lat: Double, lon: Double, nowMs: Long): WeatherReport {
            calls += lat to lon
            fail?.let { throw it }
            return WeatherReport(WeatherNow(lat, WeatherCond.CLEAR, true), emptyList(), emptyList(), 0, nowMs)
        }
    }

    @Test fun gpsWinsRoundedAndCityWithout() = runBlocking {
        val book = WeatherBook(); val src = Fake()
        assertTrue(book.tick(setOf(auto, city), 55.7558 to 37.6173, 1_000L, src))
        assertEquals(listOf(55.76 to 37.62, 55.76 to 37.62), src.calls)
        src.calls.clear()
        val book2 = WeatherBook()
        book2.tick(setOf(auto, city), null, 1_000L, src)
        assertEquals(listOf(55.79 to 49.12), src.calls)
        assertEquals(WeatherIssue.NO_PLACE, book2.state.value[auto.key]?.issue)
        assertEquals(55.79, book2.state.value[city.key]?.report?.now?.tempC)
    }

    @Test fun refreshesOnlyWhenDue() = runBlocking {
        val book = WeatherBook(); val src = Fake()
        book.tick(setOf(city), null, 0L, src)
        book.tick(setOf(city), null, WeatherSchedule.REFRESH_MS - 1, src)
        assertEquals(1, src.calls.size)
        book.tick(setOf(city), null, WeatherSchedule.REFRESH_MS, src)
        assertEquals(2, src.calls.size)
    }

    @Test fun offlineKeepsLastReportAndRetriesAfterFiveMinutes() = runBlocking {
        val book = WeatherBook()
        book.load(mapOf(city.key to report(-2.0, 0L)))
        val src = Fake(IOException("down"))
        val t0 = WeatherSchedule.REFRESH_MS
        assertFalse(book.tick(setOf(city), null, t0, src))
        val st = book.state.value[city.key]!!
        assertEquals(WeatherIssue.OFFLINE, st.issue)
        assertEquals(-2.0, st.report!!.now.tempC, 0.0)
        assertEquals(0L, st.report!!.fetchedAtMs)
        book.tick(setOf(city), null, t0 + WeatherSchedule.RETRY_MS - 1, src)
        assertEquals(1, src.calls.size)
        src.fail = WeatherParseException("bad")
        book.tick(setOf(city), null, t0 + WeatherSchedule.RETRY_MS, src)
        assertEquals(2, src.calls.size)
        assertEquals(WeatherIssue.OFFLINE, book.state.value[city.key]?.issue)
    }

    @Test fun unexpectedErrorIsOfflineNotACrash() = runBlocking {
        val book = WeatherBook()
        book.tick(setOf(city), null, 0L, Fake(IllegalStateException("okhttp")))
        assertEquals(WeatherIssue.OFFLINE, book.state.value[city.key]?.issue)
    }

    @Test fun illegalArgumentFromTheSourceIsOffline() = runBlocking {
        // OkHttp throws IllegalArgumentException for a URL it cannot build: a failure, not «no place».
        val book = WeatherBook()
        book.load(mapOf(city.key to report(4.0, 0L)))
        book.tick(setOf(city), null, WeatherSchedule.REFRESH_MS, Fake(IllegalArgumentException("unexpected url")))
        val st = book.state.value[city.key]!!
        assertEquals(WeatherIssue.OFFLINE, st.issue)
        assertEquals(4.0, st.report!!.now.tempC, 0.0)
    }

    @Test fun badGpsIsNoPlaceWithoutRequestOrFlicker() = runBlocking {
        val book = WeatherBook(); val src = Fake()
        book.tick(setOf(auto), 91.0 to 10.0, 0L, src)
        assertEquals(WeatherIssue.NO_PLACE, book.state.value[auto.key]?.issue)
        book.tick(setOf(auto), 91.0 to 10.0, 1L, src)
        assertEquals(WeatherIssue.NO_PLACE, book.state.value[auto.key]?.issue)
        assertTrue(src.calls.isEmpty())
        // a bad fix with a city falls back to the city
        book.tick(setOf(city), Double.NaN to 0.0, 2L, src)
        assertEquals(listOf(55.79 to 49.12), src.calls)
    }

    @Test fun cachedFreshReportNeedsNoNetwork() = runBlocking {
        val book = WeatherBook(); val src = Fake()
        book.load(mapOf(city.key to report(3.0, 1_000L)))
        book.tick(setOf(city), null, 2_000L, src)
        assertTrue(src.calls.isEmpty())
        assertEquals(3.0, book.state.value[city.key]!!.report!!.now.tempC, 0.0)
    }

    @Test fun loadNeverOverwritesLiveState() = runBlocking {
        val book = WeatherBook()
        book.tick(setOf(city), null, 5_000L, Fake())
        book.load(mapOf(city.key to report(-9.0, 1L)))
        assertEquals(5_000L, book.state.value[city.key]!!.report!!.fetchedAtMs)
    }

    @Test fun prunesIssueOnlyStatesNoLongerInTheLayout() = runBlocking {
        val book = WeatherBook(); val src = Fake()
        book.tick(setOf(auto, city), null, 1_000L, src)
        assertEquals(WeatherIssue.NO_PLACE, book.state.value[auto.key]?.issue)
        book.tick(setOf(city), null, 2_000L, src)
        assertEquals(setOf(city.key), book.state.value.keys)
    }

    @Test fun otherHomesReportSurvivesADifferentQuerySet() = runBlocking {
        // Graphite card on GPS, «Конструктор» brick on its own city: switching homes ticks only one key.
        val book = WeatherBook(); val src = Fake()
        val day = 86_400_000L
        book.tick(setOf(city), null, 0L, src)
        assertTrue(book.tick(setOf(auto), 55.7558 to 37.6173, 1_000L, src))
        assertEquals(setOf(auto.key, city.key), book.reports().keys)
        assertEquals(55.79, book.reports()[city.key]?.now?.tempC)
        // still kept just under 24 h; the cache a success writes is reports(), so it keeps the city too
        book.tick(setOf(auto), 55.7558 to 37.6173, day - 1, src)
        assertEquals(setOf(auto.key, city.key), book.reports().keys)
    }

    @Test fun reportOlderThanADayOffTheLayoutIsPruned() = runBlocking {
        val book = WeatherBook()
        val day = 86_400_000L
        book.load(mapOf(city.key to report(1.0, day), "open-meteo|1.00,1.00" to report(1.0, 0L)))
        book.tick(setOf(city), null, day, Fake())
        assertEquals(setOf(city.key), book.state.value.keys)
        assertEquals(setOf(city.key), book.reports().keys)
    }

    @Test fun fixArrivingClearsNoPlace() = runBlocking {
        val book = WeatherBook(); val src = Fake()
        book.load(mapOf(auto.key to report(1.0, 1_000L)))
        book.tick(setOf(auto), null, 2_000L, src)
        assertEquals(WeatherIssue.NO_PLACE, book.state.value[auto.key]?.issue)
        book.tick(setOf(auto), 10.0 to 20.0, 3_000L, src)
        assertNull(book.state.value[auto.key]?.issue)
        assertTrue(src.calls.isEmpty())
    }
}
