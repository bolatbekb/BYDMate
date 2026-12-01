package com.bydmate.bricks

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

data class WeatherCity(val name: String, val lat: Double, val lon: Double)
data class WeatherSettings(val city: WeatherCity?)

/** Weather settings kept in a brick's `extra`: only the optional city (Open-Meteo needs nothing else). */
object WeatherExtra {
    const val CITY = "city"
    const val LAT = "lat"
    const val LON = "lon"

    fun read(extra: Map<String, String>): WeatherSettings {
        val name = extra[CITY]?.trim().orEmpty()
        val lat = extra[LAT]?.toDoubleOrNull()
        val lon = extra[LON]?.toDoubleOrNull()
        val ok = name.isNotEmpty() && lat != null && lon != null && validPlace(lat, lon)
        return WeatherSettings(if (ok) WeatherCity(name, round2(lat!!), round2(lon!!)) else null)
    }

    fun withCity(extra: Map<String, String>, city: WeatherCity?): Map<String, String> {
        val base = extra - CITY - LAT - LON
        return if (city == null) base else base + (CITY to city.name) + (LAT to coordText(city.lat)) + (LON to coordText(city.lon))
    }
}

/** Finite latitude and longitude in range. */
fun validPlace(lat: Double, lon: Double): Boolean =
    lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

internal fun round2(x: Double): Double = Math.round(x * 100) / 100.0

/** One forecast request: the brick's city, or null for «where the car is» (GPS). */
data class WeatherQuery(val city: WeatherCity?) {
    val key: String get() = if (city == null) "open-meteo|auto" else "open-meteo|${coordText(city.lat)},${coordText(city.lon)}"

    /**
     * GPS wins, else the city; rounded to 2 decimals. A place out of range (or not finite) does not
     * count, so it never reaches a request and is «no place» on every tick alike.
     */
    fun place(gps: Pair<Double, Double>?): Pair<Double, Double>? {
        val p = gps?.takeIf { validPlace(it.first, it.second) }
            ?: city?.let { it.lat to it.lon }?.takeIf { validPlace(it.first, it.second) } ?: return null
        return round2(p.first) to round2(p.second)
    }
}

fun weatherQueries(layout: BrickLayout): Set<WeatherQuery> =
    layout.pages.flatMap { it.bricks }.filter { it.typeId == BrickTypes.WEATHER }
        .map { WeatherQuery(WeatherExtra.read(it.settings.extra).city) }.toSet()

enum class WeatherIssue { NO_PLACE, OFFLINE }

data class WeatherState(val report: WeatherReport? = null, val issue: WeatherIssue? = null, val lastTryMs: Long? = null)

sealed interface WeatherStep {
    data class Fetch(val query: WeatherQuery, val lat: Double, val lon: Double) : WeatherStep
    data class Mark(val query: WeatherQuery, val issue: WeatherIssue) : WeatherStep
}

object WeatherSchedule {
    const val REFRESH_MS = 1_800_000L
    const val RETRY_MS = 300_000L
    const val STALE_MS = 2_400_000L

    fun due(fetchedAtMs: Long?, lastTryMs: Long?, nowMs: Long): Boolean {
        val retryOk = lastTryMs == null || lastTryMs > nowMs || nowMs - lastTryMs >= RETRY_MS
        if (fetchedAtMs != null && nowMs < fetchedAtMs) return retryOk
        return (fetchedAtMs == null || nowMs - fetchedAtMs >= REFRESH_MS) && retryOk
    }

    fun steps(queries: Set<WeatherQuery>, states: Map<String, WeatherState>, gps: Pair<Double, Double>?, nowMs: Long): List<WeatherStep> =
        queries.sortedBy { it.key }.mapNotNull { q ->
            val place = q.place(gps) ?: return@mapNotNull WeatherStep.Mark(q, WeatherIssue.NO_PLACE)
            val st = states[q.key]
            if (due(st?.report?.fetchedAtMs, st?.lastTryMs, nowMs)) WeatherStep.Fetch(q, place.first, place.second) else null
        }

    fun ok(report: WeatherReport, nowMs: Long) = WeatherState(report, null, nowMs)

    fun failed(state: WeatherState?, issue: WeatherIssue, nowMs: Long) = WeatherState(state?.report, issue, nowMs)

    fun stale(report: WeatherReport, nowMs: Long): Boolean = nowMs - report.fetchedAtMs > STALE_MS
}

enum class LaterWhen { EVENING, MORNING }

object WeatherPick {
    private const val TOLERANCE_SEC = 5_400L

    private fun local(r: WeatherReport, nowMs: Long): LocalDateTime =
        LocalDateTime.ofEpochSecond(nowMs / 1000 + r.utcOffsetSec, 0, ZoneOffset.UTC)

    private fun epochOf(r: WeatherReport, ldt: LocalDateTime): Long = ldt.toEpochSecond(ZoneOffset.UTC) - r.utcOffsetSec

    private fun nearest(r: WeatherReport, targetSec: Long): WeatherHour? =
        r.hours.minByOrNull { Math.abs(it.epochSec - targetSec) }?.takeIf { Math.abs(it.epochSec - targetSec) <= TOLERANCE_SEC }

    /** 20:00 today while local time is before 18:00, else 08:00 tomorrow. */
    fun later(r: WeatherReport, nowMs: Long): Pair<LaterWhen, WeatherHour>? {
        val l = local(r, nowMs)
        val (w, at) = if (l.hour < 18) LaterWhen.EVENING to l.toLocalDate().atTime(20, 0)
        else LaterWhen.MORNING to l.toLocalDate().plusDays(1).atTime(8, 0)
        return nearest(r, epochOf(r, at))?.let { w to it }
    }

    /** First whole hour after now, then every [stepH] hours; targets with no data are skipped. */
    fun nextHours(r: WeatherReport, nowMs: Long, count: Int, stepH: Int = 3): List<WeatherHour> {
        if (count <= 0 || stepH <= 0) return emptyList()
        val first = epochOf(r, local(r, nowMs).withMinute(0).withSecond(0).withNano(0).plusHours(1))
        return (0 until count).mapNotNull { nearest(r, first + it * stepH * 3600L) }
    }

    fun today(r: WeatherReport, nowMs: Long): WeatherDay? {
        val d = local(r, nowMs).toLocalDate()
        return r.days.firstOrNull { it.date == d }
    }

    /** Days from today on (today included). */
    fun days(r: WeatherReport, nowMs: Long, count: Int): List<WeatherDay> {
        val d: LocalDate = local(r, nowMs).toLocalDate()
        return r.days.filter { it.date >= d }.sortedBy { it.date }.take(count.coerceAtLeast(0))
    }
}

data class WeatherShow(val minMax: Boolean, val later: Boolean, val condText: Boolean, val hours: Int, val days: Int)

fun weatherShow(size: BrickSize): WeatherShow = when (size) {
    BrickSize.C1x1 -> WeatherShow(false, false, false, 0, 0)
    BrickSize.C2x1 -> WeatherShow(true, false, false, 0, 0)
    BrickSize.C3x1 -> WeatherShow(false, true, false, 0, 0)
    BrickSize.S, BrickSize.C4x2, BrickSize.C3x3 -> WeatherShow(true, false, true, 3, 0)
    BrickSize.M, BrickSize.C3x4 -> WeatherShow(true, false, true, 4, 0)
    BrickSize.C4x4 -> WeatherShow(true, false, true, 4, 5)
    BrickSize.L -> WeatherShow(true, false, true, 6, 5)
}
