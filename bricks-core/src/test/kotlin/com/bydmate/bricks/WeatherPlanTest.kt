package com.bydmate.bricks

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherPlanTest {
    private val auto = WeatherQuery(null)
    private val msq = WeatherQuery(WeatherCity("Москва", 55.76, 37.62))
    private fun wx(id: String, extra: Map<String, String> = emptyMap(), r: CellRect = CellRect(0, 0, 3, 2)) =
        BrickInstance(id, BrickTypes.WEATHER, STANDARD_DESIGN, r, BrickSettings(extra = extra))

    @Test fun extraRoundTrip() {
        assertEquals(WeatherSettings(null), WeatherExtra.read(emptyMap()))
        assertEquals(WeatherSettings(WeatherCity("Москва", 55.76, 37.62)),
            WeatherExtra.read(mapOf("city" to "Москва", "lat" to "55.7558", "lon" to "37.6173")))
        assertNull(WeatherExtra.read(mapOf("city" to "X", "lat" to "x", "lon" to "1")).city)
        assertNull(WeatherExtra.read(mapOf("city" to "X", "lat" to "95", "lon" to "1")).city)
        assertNull(WeatherExtra.read(mapOf("city" to " ", "lat" to "5", "lon" to "1")).city)
        val e = WeatherExtra.withCity(mapOf("style" to "x"), WeatherCity("Казань", 55.7961, 49.1064))
        assertEquals(mapOf("style" to "x", "city" to "Казань", "lat" to "55.80", "lon" to "49.11"), e)
        assertEquals(mapOf("style" to "x"), WeatherExtra.withCity(e, null))
    }
    @Test fun iconsDefaultAndDecoding() {
        assertEquals(WeatherIcons.ANIMATED, WeatherSettings(null).icons)
        assertEquals(WeatherIcons.ANIMATED, WeatherExtra.read(emptyMap()).icons)
        assertEquals(WeatherIcons.ANIMATED, WeatherExtra.read(mapOf("city" to "Москва", "lat" to "55.76", "lon" to "37.62")).icons)
        assertEquals(WeatherIcons.ANIMATED, WeatherExtra.read(mapOf("icons" to "animated")).icons)
        assertEquals(WeatherIcons.CLASSIC, WeatherExtra.read(mapOf("icons" to "classic")).icons)
        assertEquals(WeatherIcons.ANIMATED, WeatherExtra.read(mapOf("icons" to "neon")).icons)
        val city = WeatherCity("Казань", 55.80, 49.11)
        val e = WeatherExtra.withIcons(WeatherExtra.withCity(emptyMap(), city), WeatherIcons.CLASSIC)
        assertEquals(WeatherSettings(city, WeatherIcons.CLASSIC), WeatherExtra.read(e))
        assertEquals(WeatherIcons.CLASSIC, WeatherExtra.read(WeatherExtra.withCity(e, null)).icons)
        assertEquals(WeatherIcons.ANIMATED, WeatherExtra.read(WeatherExtra.withIcons(e, WeatherIcons.ANIMATED)).icons)
    }
    @Test fun queryKeys() { assertEquals("open-meteo|auto", auto.key); assertEquals("open-meteo|55.76,37.62", msq.key) }
    @Test fun queriesOfLayout() {
        val l = BrickLayout(pages = listOf(BrickPage("p", listOf(wx("a"), wx("b", r = CellRect(3, 0, 3, 2)),
            wx("c", mapOf("city" to "Москва", "lat" to "55.76", "lon" to "37.62"), CellRect(6, 0, 3, 2))))))
        assertEquals(setOf(auto, msq), weatherQueries(l))
    }
    @Test fun templatesHaveNoWeatherQueries() {
        assertTrue(weatherQueries(Templates.default(true)).isEmpty()); assertTrue(weatherQueries(Templates.default(false)).isEmpty())
    }
    @Test fun firstWeatherCityOfLayout() {
        val l = BrickLayout(pages = listOf(BrickPage("p", listOf(
            wx("a"), wx("c", mapOf("city" to "Москва", "lat" to "55.76", "lon" to "37.62"), CellRect(6, 0, 3, 2))))))
        assertEquals(WeatherCity("Москва", 55.76, 37.62), firstWeatherCity(l))
        assertNull(firstWeatherCity(BrickLayout(pages = listOf(BrickPage("p", listOf(wx("a")))))))
        assertNull(firstWeatherCity(Templates.default(false)))
    }
    @Test fun dueTable() {
        assertTrue(WeatherSchedule.due(null, null, 0)); assertFalse(WeatherSchedule.due(0, 0, 1_799_999))
        assertTrue(WeatherSchedule.due(0, 0, 1_800_000)); assertFalse(WeatherSchedule.due(0, 1_800_000, 1_860_000))
        assertTrue(WeatherSchedule.due(0, 1_800_000, 2_100_000)); assertTrue(WeatherSchedule.due(600_000, null, 0))
    }
    @Test fun clockBehindReportStillHonoursRetryGate() {
        assertFalse(WeatherSchedule.due(10_000_000, 5_000_000, 5_060_000))
        assertTrue(WeatherSchedule.due(10_000_000, 5_000_000, 5_300_000))
        assertTrue(WeatherSchedule.due(10_000_000, null, 5_000_000))
    }
    @Test fun stepsNeedPlace() = assertEquals(listOf(WeatherStep.Mark(auto, WeatherIssue.NO_PLACE)),
        WeatherSchedule.steps(setOf(auto), emptyMap(), null, 0))
    @Test fun gpsWinsAndIsRounded() {
        assertEquals(listOf(WeatherStep.Fetch(auto, 55.76, 37.62)), WeatherSchedule.steps(setOf(auto), emptyMap(), 55.7558 to 37.6173, 0))
        assertEquals(listOf(WeatherStep.Fetch(msq, 59.94, 30.31)), WeatherSchedule.steps(setOf(msq), emptyMap(), 59.9386 to 30.3141, 0))
    }
    @Test fun badGpsFallsBackToCityOrNoPlace() {
        assertEquals(listOf(WeatherStep.Fetch(msq, 55.76, 37.62)), WeatherSchedule.steps(setOf(msq), emptyMap(), 91.0 to 1.0, 0))
        assertEquals(listOf(WeatherStep.Mark(auto, WeatherIssue.NO_PLACE)), WeatherSchedule.steps(setOf(auto), emptyMap(), Double.NaN to 1.0, 0))
        assertNull(auto.place(1.0 to 181.0))
        assertNull(WeatherQuery(WeatherCity("X", 95.0, 1.0)).place(null))
    }
    @Test fun cityWhenNoGps() = assertEquals(listOf(WeatherStep.Fetch(msq, 55.76, 37.62)),
        WeatherSchedule.steps(setOf(msq), emptyMap(), null, 0))
    @Test fun stepsSortedByKey() = assertEquals(listOf(msq, auto),
        WeatherSchedule.steps(setOf(msq, auto), emptyMap(), 1.0 to 1.0, 0).map { (it as WeatherStep.Fetch).query })
    @Test fun notDueNoStep() = assertEquals(emptyList<WeatherStep>(),
        WeatherSchedule.steps(setOf(auto), mapOf(auto.key to WeatherSchedule.ok(report(0), 0)), 1.0 to 1.0, 60_000))
    @Test fun failureKeepsLastReport() {
        val r = report(0)
        assertEquals(WeatherState(r, WeatherIssue.OFFLINE, 10), WeatherSchedule.failed(WeatherState(r, null, 0), WeatherIssue.OFFLINE, 10))
        assertEquals(WeatherState(null, WeatherIssue.OFFLINE, 10), WeatherSchedule.failed(null, WeatherIssue.OFFLINE, 10))
    }
    @Test fun stale() { assertFalse(WeatherSchedule.stale(report(0), 2_400_000)); assertTrue(WeatherSchedule.stale(report(0), 2_400_001)) }

    // Hourly report, 2026-12-01 00:00 MSK .. 2026-12-02 23:00 MSK, temp = index
    private val start = 1_796_072_400L
    private fun report(at: Long) = WeatherReport(WeatherNow(0.0, WeatherCond.CLEAR, true),
        (0 until 48).map { WeatherHour(start + it * 3600L, it.toDouble(), WeatherCond.CLEAR) },
        listOf(WeatherDay(LocalDate.of(2026, 12, 1), -5.0, 1.0, WeatherCond.CLEAR), WeatherDay(LocalDate.of(2026, 12, 2), -3.0, 2.0, WeatherCond.SNOW)),
        10_800, at)
    private fun msk(day: Int, h: Int, m: Int = 0) = (start + (day - 1) * 86_400L + h * 3600L + m * 60L) * 1000
    @Test fun nextHoursEveryThree() = assertEquals(listOf(13.0, 16.0, 19.0), WeatherPick.nextHours(report(0), msk(1, 12, 30), 3).map { it.tempC })
    @Test fun todayAndDays() {
        assertEquals(LocalDate.of(2026, 12, 1), WeatherPick.today(report(0), msk(1, 23, 30))!!.date)
        assertEquals(listOf(LocalDate.of(2026, 12, 2)), WeatherPick.days(report(0), msk(2, 1), 5).map { it.date })
    }

    /**
     * The cluster draws the weather too: a page with the cluster and no «Погода» brick must still fetch it
     * (owner 2026-12-08: the cluster's forecast went missing, on the car and on a fresh install).
     */
    @Test fun theClusterNeedsTheWeatherToo() {
        val cluster = BrickInstance("c", BrickTypes.CLUSTER, STANDARD_DESIGN, CellRect(0, 0, 12, 6))
        val bat = BrickInstance("b", BrickTypes.BATTERY, STANDARD_DESIGN, CellRect(0, 0, 3, 2))
        assertTrue(hasWeatherBrick(BrickLayout(pages = listOf(BrickPage("p", listOf(cluster))))))
        assertFalse(hasWeatherBrick(BrickLayout(pages = listOf(BrickPage("p", listOf(bat))))))
    }
}
