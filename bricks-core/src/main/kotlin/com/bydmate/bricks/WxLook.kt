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

/**
 * End of the first unbroken storm (THUNDER or THUNDER_HAIL) run of the window, following the run past the window
 * through [WeatherReport.hours]; null without a storm hour in the window (a storm «now» alone gives no end to show).
 */
private fun stormUntil(r: WeatherReport, nowSec: Long): Long? {
    val first = windowHours(r, nowSec, STORM_WINDOW_H).firstOrNull { it.cond.storm } ?: return null
    var end = first.epochSec + HOUR_SEC
    val byStart = r.hours.associateBy { it.epochSec }
    while (byStart[end]?.cond.storm) end += HOUR_SEC
    return end
}

/**
 * The single alert chip for [r] at [nowMs] (epoch ms) with [n] as «now» (the report's own, or [wxNowAt]'s for a
 * stale one); the first rule that holds wins.
 * Windows: an hour counts when `epochSec + 3600 > nowSec && epochSec <= nowSec + N * 3600`.
 *
 * | # | Alert  | Rule |
 * |---|--------|------|
 * | 1 | Storm  | a storm hour (THUNDER or THUNDER_HAIL) in the 6 h window; until = end of the first unbroken storm run (followed past the window); a storm «now» without a storm hour has no end, so no chip |
 * | 2 | Ice    | now is SLEET or a SLEET hour in the 6 h window |
 * | 3 | Frost  | now.tempC <= -15.0 |
 * | 4 | Precip | max of now.precipProb and the 3 h window hours' precipProb >= 50, that max |
 * | 5 | Gusts  | now.gustMs rounded (half up) >= 10, the rounded value |
 * | 6 | Uv     | now.isDay and uvLevel(round(now.uv)) is not null |
 */
fun wxAlert(r: WeatherReport, nowMs: Long, n: WeatherNow = r.now): WxAlert? {
    val nowSec = Math.floorDiv(nowMs, 1000L)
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
fun wxArrangement(size: BrickSize): WxArrangement = when (size.form) {
    SizeForm.CELL, SizeForm.COLUMN -> WxArrangement.TINY
    SizeForm.ROW -> WxArrangement.ROW
    SizeForm.BOX, SizeForm.PAGE -> {
        val wide = size.w >= WX_WIDE_COLS
        when {
            size.h <= 2 -> if (wide) WxArrangement.MAIN_PANEL else WxArrangement.COMPACT
            wide -> WxArrangement.FULL
            size.h == 3 -> WxArrangement.TALL
            else -> WxArrangement.TALL_HOURS
        }
    }
}

/** From 4 columns a box is wide: the main panel at 2 rows, the full card from 3. */
private const val WX_WIDE_COLS = 4

/** The WIDE reference box (mockup px): FULL's 258 height and the width its one row needs. */
const val WX_WIDE_W = 628f
const val WX_WIDE_H = 258f

/**
 * Graphite slot to layout: WIDE once the slot is at least as wide as WIDE's box ([WX_WIDE_W] × [WX_WIDE_H],
 * ≈ 2.43:1), so its row fits at the height's scale; else FULL. The home's centre slot is always 846 × 404
 * design px (2.09:1): FULL.
 */
fun graphiteArrangement(w: Float, h: Float): WxArrangement =
    if (w * WX_WIDE_H >= h * WX_WIDE_W) WxArrangement.WIDE else WxArrangement.FULL

/** Local hours drawn as day when the forecast has no `is_day` for an hour. */
val WX_DAY_HOURS = 7..19

/** The hour of [epochSec] at the report's place. */
fun wxLocalHour(r: WeatherReport, epochSec: Long): Int =
    Math.floorMod(epochSec + r.utcOffsetSec, DAY_SEC).toInt() / HOUR_SEC.toInt()

/** Whether [h] is drawn by day: its own `is_day`, else its local hour in [WX_DAY_HOURS]. */
fun wxHourIsDay(r: WeatherReport, h: WeatherHour): Boolean = h.isDay ?: (wxLocalHour(r, h.epochSec) in WX_DAY_HOURS)

private const val DAY_SEC = 86_400L

/**
 * «Now» at [nowMs]: the report's own while it is fresh (at most [staleMs] old, or from the future); for a
 * stale one the forecast hour covering [nowMs] — its temperature, condition, day/night ([wxHourIsDay]) and
 * precipitation chance; feels-like, wind, gusts, humidity and UV are unknown (null). Null when no hour
 * covers [nowMs]: the caller keeps the old «now», muted, and shows no chip.
 */
fun wxNowAt(r: WeatherReport, nowMs: Long, staleMs: Long): WeatherNow? {
    if (nowMs - r.fetchedAtMs <= staleMs) return r.now
    val nowSec = Math.floorDiv(nowMs, 1000L)
    val h = r.hours.firstOrNull { nowSec >= it.epochSec && nowSec < it.epochSec + HOUR_SEC } ?: return null
    return WeatherNow(h.tempC, h.cond, wxHourIsDay(r, h), precipProb = h.precipProb)
}
