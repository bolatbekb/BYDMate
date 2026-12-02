package com.bydmate.bricks

/** Background mood of the weather card. */
enum class WxMood { SUN, PARTLY_DAY, OVERCAST, RAIN, STORM, SNOW, CLEAR_NIGHT, CLOUDY_NIGHT, NONE }

/** Card mood for a condition; night only changes CLEAR and PARTLY. */
fun wxMood(cond: WeatherCond, isDay: Boolean): WxMood = when (cond) {
    WeatherCond.CLEAR -> if (isDay) WxMood.SUN else WxMood.CLEAR_NIGHT
    WeatherCond.PARTLY -> if (isDay) WxMood.PARTLY_DAY else WxMood.CLOUDY_NIGHT
    WeatherCond.CLOUDY, WeatherCond.FOG -> WxMood.OVERCAST
    WeatherCond.DRIZZLE, WeatherCond.RAIN, WeatherCond.SHOWERS -> WxMood.RAIN
    WeatherCond.THUNDER, WeatherCond.THUNDER_HAIL -> WxMood.STORM
    WeatherCond.SNOW, WeatherCond.SLEET -> WxMood.SNOW
    WeatherCond.UNKNOWN -> WxMood.NONE
}

/**
 * Which hero / hour-strip icon to draw. SLEET (freezing drizzle / rain), SHOWERS and STORM_HAIL are not in
 * the owner's mockups; they are drawn in the same style (owner, 2026-12-02).
 */
enum class WxArt { SUN, PARTLY, CLOUD, DRIZZLE, RAIN, FOG, STORM, SNOW, MOON, MOON_CLOUD, SLEET, SHOWERS, STORM_HAIL }

/** Icon for a condition; night only changes CLEAR and PARTLY; UNKNOWN draws a plain cloud. */
fun wxArt(cond: WeatherCond, isDay: Boolean): WxArt = when (cond) {
    WeatherCond.CLEAR -> if (isDay) WxArt.SUN else WxArt.MOON
    WeatherCond.PARTLY -> if (isDay) WxArt.PARTLY else WxArt.MOON_CLOUD
    WeatherCond.CLOUDY, WeatherCond.UNKNOWN -> WxArt.CLOUD
    WeatherCond.FOG -> WxArt.FOG
    WeatherCond.DRIZZLE -> WxArt.DRIZZLE
    WeatherCond.RAIN -> WxArt.RAIN
    WeatherCond.SHOWERS -> WxArt.SHOWERS
    WeatherCond.THUNDER -> WxArt.STORM
    WeatherCond.THUNDER_HAIL -> WxArt.STORM_HAIL
    WeatherCond.SNOW -> WxArt.SNOW
    WeatherCond.SLEET -> WxArt.SLEET
}

enum class UvLevel { MODERATE, HIGH, VERY_HIGH, EXTREME }

/** UV band: below 3 null, 3-5, 6-7, 8-10, 11 and up. */
fun uvLevel(uv: Int): UvLevel? = when {
    uv < 3 -> null
    uv <= 5 -> UvLevel.MODERATE
    uv <= 7 -> UvLevel.HIGH
    uv <= 10 -> UvLevel.VERY_HIGH
    else -> UvLevel.EXTREME
}

/** The one warning chip of the card. */
sealed interface WxAlert {
    data class Storm(val untilEpochSec: Long) : WxAlert
    data object Ice : WxAlert
    data object Frost : WxAlert
    data class Precip(val pct: Int) : WxAlert
    data class Gusts(val ms: Int) : WxAlert
    data class Uv(val index: Int, val level: UvLevel) : WxAlert
}

private const val HOUR_SEC = 3600L
private const val STORM_WINDOW_H = 6
private const val PRECIP_WINDOW_H = 3
private const val FROST_C = -15.0
private const val PRECIP_MIN = 50
private const val GUSTS_MIN = 10

/** Hours overlapping [nowSec, nowSec + [windowH] h]: an hour is in when it ends after now and starts by the window end. */
private fun windowHours(r: WeatherReport, nowSec: Long, windowH: Int): List<WeatherHour> =
    r.hours.filter { it.epochSec + HOUR_SEC > nowSec && it.epochSec <= nowSec + windowH * HOUR_SEC }

/** A thunderstorm, with or without hail. */
private val WeatherCond?.storm: Boolean get() = this == WeatherCond.THUNDER || this == WeatherCond.THUNDER_HAIL

/** End of the first unbroken storm (THUNDER or THUNDER_HAIL) run of the window, following the run past the window through [WeatherReport.hours]. */
private fun stormUntil(r: WeatherReport, nowSec: Long): Long? {
    val first = windowHours(r, nowSec, STORM_WINDOW_H).firstOrNull { it.cond.storm }
    if (first == null) {
        return if (r.now.cond.storm) Math.floorDiv(nowSec, HOUR_SEC) * HOUR_SEC + HOUR_SEC else null
    }
    var end = first.epochSec + HOUR_SEC
    val byStart = r.hours.associateBy { it.epochSec }
    while (byStart[end]?.cond.storm) end += HOUR_SEC
    return end
}

/**
 * The single alert chip for [r] at [nowMs] (epoch ms); the first rule that holds wins.
 * Windows: an hour counts when `epochSec + 3600 > nowSec && epochSec <= nowSec + N * 3600`.
 *
 * | # | Alert  | Rule |
 * |---|--------|------|
 * | 1 | Storm  | now is a storm (THUNDER or THUNDER_HAIL) or a storm hour in the 6 h window; until = end of the first unbroken storm run (followed past the window), or the end of the current hour when only now is a storm |
 * | 2 | Ice    | now is SLEET or a SLEET hour in the 6 h window |
 * | 3 | Frost  | now.tempC <= -15.0 |
 * | 4 | Precip | max of now.precipProb and the 3 h window hours' precipProb >= 50, that max |
 * | 5 | Gusts  | now.gustMs rounded (half up) >= 10, the rounded value |
 * | 6 | Uv     | now.isDay and uvLevel(round(now.uv)) is not null |
 */
fun wxAlert(r: WeatherReport, nowMs: Long): WxAlert? {
    val nowSec = Math.floorDiv(nowMs, 1000L)
    val n = r.now
    stormUntil(r, nowSec)?.let { return WxAlert.Storm(it) }
    if (n.cond == WeatherCond.SLEET || windowHours(r, nowSec, STORM_WINDOW_H).any { it.cond == WeatherCond.SLEET }) {
        return WxAlert.Ice
    }
    if (n.tempC <= FROST_C) return WxAlert.Frost
    val pp = (listOfNotNull(n.precipProb) + windowHours(r, nowSec, PRECIP_WINDOW_H).mapNotNull { it.precipProb }).maxOrNull()
    if (pp != null && pp >= PRECIP_MIN) return WxAlert.Precip(pp)
    n.gustMs?.let { g ->
        val rounded = Math.round(g).toInt()
        if (rounded >= GUSTS_MIN) return WxAlert.Gusts(rounded)
    }
    if (n.isDay) {
        n.uv?.let { u ->
            val idx = Math.round(u).toInt()
            uvLevel(idx)?.let { return WxAlert.Uv(idx, it) }
        }
    }
    return null
}

/** How the weather card lays out its parts. */
enum class WxArrangement { FULL, WIDE, TALL_HOURS, TALL, MAIN_PANEL, COMPACT, ROW, TINY }

/** Brick size to layout. */
fun wxArrangement(size: BrickSize): WxArrangement = when (size) {
    BrickSize.L, BrickSize.C4x4, BrickSize.M -> WxArrangement.FULL
    BrickSize.C3x4 -> WxArrangement.TALL_HOURS
    BrickSize.C3x3 -> WxArrangement.TALL
    BrickSize.C4x2 -> WxArrangement.MAIN_PANEL
    BrickSize.S -> WxArrangement.COMPACT
    BrickSize.C3x1, BrickSize.C2x1 -> WxArrangement.ROW
    BrickSize.C1x1 -> WxArrangement.TINY
}

/** Graphite slot to layout: WIDE from 2:1, else FULL. */
fun graphiteArrangement(w: Float, h: Float): WxArrangement = if (w >= 2 * h) WxArrangement.WIDE else WxArrangement.FULL
