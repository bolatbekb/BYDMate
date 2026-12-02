@file:Suppress("TooManyFunctions") // the weather brick split into small composables by size

package com.bydmate.app.ui.home.bricks

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.fork.bricks.weather.BrickWeather
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.home.graphite.rememberGrLang
import com.bydmate.app.ui.home.graphite.words
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.LaterWhen
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.WeatherCond
import com.bydmate.bricks.WeatherDay
import com.bydmate.bricks.WeatherExtra
import com.bydmate.bricks.WeatherHour
import com.bydmate.bricks.WeatherIssue
import com.bydmate.bricks.WeatherPick
import com.bydmate.bricks.WeatherQuery
import com.bydmate.bricks.WeatherReport
import com.bydmate.bricks.WeatherSchedule
import com.bydmate.bricks.WeatherShow
import com.bydmate.bricks.clockParts
import com.bydmate.bricks.shape
import com.bydmate.bricks.sizeOf
import com.bydmate.bricks.tempText
import com.bydmate.bricks.weatherShow
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/** The line icon of a condition (ruling 22): clear and partly have a night variant. */
@DrawableRes
internal fun wxIconRes(c: WeatherCond, day: Boolean, color: Boolean = false): Int =
    if (color) wxColorIconRes(c, day) else wxMonoIconRes(c, day)

@DrawableRes
private fun wxMonoIconRes(c: WeatherCond, day: Boolean): Int = when (c) {
    WeatherCond.CLEAR -> if (day) R.drawable.bricks_wx_clear_day else R.drawable.bricks_wx_clear_night
    WeatherCond.PARTLY -> if (day) R.drawable.bricks_wx_partly_day else R.drawable.bricks_wx_partly_night
    WeatherCond.CLOUDY -> R.drawable.bricks_wx_cloudy
    WeatherCond.FOG -> R.drawable.bricks_wx_fog
    WeatherCond.DRIZZLE -> R.drawable.bricks_wx_drizzle
    WeatherCond.RAIN -> R.drawable.bricks_wx_rain
    WeatherCond.SHOWERS -> R.drawable.bricks_wx_showers
    WeatherCond.SLEET -> R.drawable.bricks_wx_sleet
    WeatherCond.SNOW -> R.drawable.bricks_wx_snow
    WeatherCond.THUNDER -> R.drawable.bricks_wx_thunder
    WeatherCond.UNKNOWN -> R.drawable.bricks_wx_unknown
}

/** The multicolour variant of the same icons (used when `BricksHomeSettings.colorful`). */
@DrawableRes
private fun wxColorIconRes(c: WeatherCond, day: Boolean): Int = when (c) {
    WeatherCond.CLEAR -> if (day) R.drawable.bricks_wx_clear_day_color else R.drawable.bricks_wx_clear_night_color
    WeatherCond.PARTLY -> if (day) R.drawable.bricks_wx_partly_day_color else R.drawable.bricks_wx_partly_night_color
    WeatherCond.CLOUDY -> R.drawable.bricks_wx_cloudy_color
    WeatherCond.FOG -> R.drawable.bricks_wx_fog_color
    WeatherCond.DRIZZLE -> R.drawable.bricks_wx_drizzle_color
    WeatherCond.RAIN -> R.drawable.bricks_wx_rain_color
    WeatherCond.SHOWERS -> R.drawable.bricks_wx_showers_color
    WeatherCond.SLEET -> R.drawable.bricks_wx_sleet_color
    WeatherCond.SNOW -> R.drawable.bricks_wx_snow_color
    WeatherCond.THUNDER -> R.drawable.bricks_wx_thunder_color
    WeatherCond.UNKNOWN -> R.drawable.bricks_wx_unknown_color
}

/** The name of a condition. */
@StringRes
internal fun wxNameRes(c: WeatherCond): Int = when (c) {
    WeatherCond.CLEAR -> R.string.bricks_wx_clear
    WeatherCond.PARTLY -> R.string.bricks_wx_partly
    WeatherCond.CLOUDY -> R.string.bricks_wx_cloudy
    WeatherCond.FOG -> R.string.bricks_wx_fog
    WeatherCond.DRIZZLE -> R.string.bricks_wx_drizzle
    WeatherCond.RAIN -> R.string.bricks_wx_rain
    WeatherCond.SHOWERS -> R.string.bricks_wx_showers
    WeatherCond.SLEET -> R.string.bricks_wx_sleet
    WeatherCond.SNOW -> R.string.bricks_wx_snow
    WeatherCond.THUNDER -> R.string.bricks_wx_thunder
    WeatherCond.UNKNOWN -> R.string.bricks_wx_unknown
}

/** Hours of the forecast drawn with the day icons (no sun data per hour). */
private val DAY_HOURS = 7..19

/** What one brick draws from: the report, the time, the 12/24 h setting and whether it is stale. */
private class WxData(
    val r: WeatherReport,
    val nowMs: Long,
    val is24: Boolean,
    val stale: Boolean,
    val noPlace: Boolean,
) {
    fun localHour(h: WeatherHour): Int = LocalDateTime.ofEpochSecond(h.epochSec + r.utcOffsetSec, 0, ZoneOffset.UTC).hour
}

/**
 * «Погода» (rulings 18, 19, 21): the brick's place (GPS, else its city) and what its size shows.
 * Without a report, the issue («Нет места…», «Нет связи») or «—»; a stale report is drawn with a
 * muted temperature and, from S on, its fetch time. Recomposes once a minute and on a new state.
 */
@Composable
fun WeatherBrick(instance: BrickInstance) {
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val key = remember(instance.settings.extra) { WeatherQuery(WeatherExtra.read(instance.settings.extra).city).key }
    val states by BrickWeather.state.collectAsStateWithLifecycle()
    val st = states[key]
    val minute by rememberMinuteNow()
    val context = LocalContext.current
    val is24 = remember(minute, context) { DateFormat.is24HourFormat(context) }
    val nowMs = remember(minute) { minute.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val report = st?.report
    BrickCard {
        val pad = if (size.shape == SizeShape.TINY) 8.dp else 14.dp
        Box(Modifier.fillMaxSize().padding(pad)) {
            if (report == null) {
                WxEmpty(size.shape, st?.issue)
            } else {
                val data = WxData(
                    report, nowMs, is24, WeatherSchedule.stale(report, nowMs), st?.issue == WeatherIssue.NO_PLACE,
                )
                WxFace(size, weatherShow(size), data)
            }
        }
    }
}

/** No report yet: the unknown icon and the issue, or «—» while the first answer is on its way. */
@Composable
private fun WxEmpty(shape: SizeShape, issue: WeatherIssue?) {
    val p = SkinState.palette
    val text = when {
        shape == SizeShape.TINY || issue == null -> DASH
        issue == WeatherIssue.NO_PLACE -> stringResource(R.string.bricks_weather_no_place)
        else -> stringResource(R.string.bricks_weather_offline)
    }
    val style = brickText(p.textMuted, FontWeight.Medium)
    if (shape == SizeShape.ROW) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            WxIcon(WeatherCond.UNKNOWN, true, Modifier.fillMaxHeight().aspectRatio(1f), p.textMuted)
            FitText(text, style, maxSize = 26f, minSize = 12f, modifier = Modifier.weight(1f).padding(start = 10.dp))
        }
    } else {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            WxIcon(WeatherCond.UNKNOWN, true, Modifier.fillMaxWidth().weight(1f), p.textMuted)
            FitText(text, style, maxSize = 26f, minSize = 12f, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** The mono tinted icon, or with [color] the multicolour one (dimmed when [stale]). */
@Composable
private fun WxIcon(
    c: WeatherCond,
    day: Boolean,
    modifier: Modifier,
    tint: Color = SkinState.palette.textPrimary,
    color: Boolean = false,
    stale: Boolean = false,
) {
    if (color && BricksHomeSettings.colorful) {
        Image(
            painterResource(wxIconRes(c, day, true)),
            contentDescription = stringResource(wxNameRes(c)),
            modifier = modifier,
            alpha = if (stale) STALE_ICON_ALPHA else 1f,
        )
    } else {
        Icon(painterResource(wxIconRes(c, day)), contentDescription = stringResource(wxNameRes(c)), tint = tint, modifier = modifier)
    }
}

@Composable
private fun tempColor(d: WxData): Color = if (d.stale) SkinState.palette.textMuted else SkinState.palette.textPrimary

/** A temperature fitted into [modifier]'s place. */
@Composable
private fun Temp(text: String, maxSize: Float, color: Color, hero: Boolean, modifier: Modifier) {
    FitText(text, brickNumber(text, maxSize, color, hero), maxSize = maxSize, minSize = 10f, modifier = modifier)
}

/** A word line (a label, a time, a weekday) in the muted colour. */
@Composable
private fun Words(text: String, maxSize: Float, modifier: Modifier, color: Color = SkinState.palette.textMuted) {
    FitText(text, brickText(color, FontWeight.Medium), maxSize = maxSize, minSize = 10f, modifier = modifier)
}

private fun minMax(d: WeatherDay): String = "${tempText(d.minC)}…${tempText(d.maxC)}"

/** «15:00», «3 PM» or «下午3» as the system clock is set. */
@Composable
private fun hourText(hour: Int, is24: Boolean): String {
    val parts = clockParts(hour, 0, is24)
    return amPmText(if (parts.pm == null) "${parts.hours}:${parts.minutes}" else parts.hours, parts.pm)
}

@Composable
private fun WxFace(size: BrickSize, show: WeatherShow, d: WxData) {
    val r = d.r
    val today = if (show.minMax) WeatherPick.today(r, d.nowMs) else null
    when {
        size == BrickSize.C1x1 -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            WxIcon(r.now.cond, r.now.isDay, Modifier.fillMaxWidth().weight(TINY_ICON_SHARE).padding(bottom = 2.dp), color = true, stale = d.stale)
            Temp(tempText(r.now.tempC), 40f, tempColor(d), true, Modifier.weight(1f - TINY_ICON_SHARE))
        }
        size.shape == SizeShape.ROW -> Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WxIcon(r.now.cond, r.now.isDay, Modifier.fillMaxHeight().aspectRatio(1f), color = true, stale = d.stale)
            Temp(tempText(r.now.tempC), 40f, tempColor(d), true, Modifier.weight(1f))
            if (today != null) Words(minMax(today), 26f, Modifier.weight(1f))
            if (show.later) Later(d, Modifier.weight(LATER_WEIGHT).fillMaxHeight())
        }
        size == BrickSize.L -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NowBlock(d, today, show, Modifier.weight(1f))
                HoursRow(d, show.hours, Modifier.weight(1f))
            }
            DaysColumn(d, show.days, Modifier.weight(DAYS_WEIGHT).fillMaxHeight())
        }
        size.shape == SizeShape.TALL -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NowBlock(d, today, show, Modifier.weight(NOW_WEIGHT_TALL))
            HoursColumn(d, show.hours, Modifier.weight(1f))
        }
        else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NowBlock(d, today, show, Modifier.weight(1f))
            if (show.hours > 0) HoursRow(d, show.hours, Modifier.weight(1f))
            if (show.days > 0) DaysRow(d, show.days, Modifier.weight(1f))
        }
    }
}

/** 3×1: «Вечером» (20:00 today) or «Утром» (08:00 tomorrow) with its icon and temperature. */
@Composable
private fun Later(d: WxData, modifier: Modifier) {
    val later = WeatherPick.later(d.r, d.nowMs) ?: return
    val (whenIs, h) = later
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Words(
            stringResource(if (whenIs == LaterWhen.EVENING) R.string.bricks_weather_evening else R.string.bricks_weather_morning),
            22f, Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
            WxIcon(h.cond, d.localHour(h) in DAY_HOURS, Modifier.fillMaxHeight().aspectRatio(1f), color = true, stale = d.stale)
            Temp(tempText(h.tempC), 30f, tempColor(d), false, Modifier.weight(1f).padding(start = 6.dp))
        }
    }
}

/** Now: the icon, the temperature, the condition, today's min…max and, when stale, the fetch time. */
@Composable
private fun NowBlock(d: WxData, today: WeatherDay?, show: WeatherShow, modifier: Modifier) {
    val p = SkinState.palette
    val r = d.r
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        WxIcon(r.now.cond, r.now.isDay, Modifier.fillMaxHeight().aspectRatio(1f), color = true, stale = d.stale)
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp), verticalArrangement = Arrangement.Center) {
            Temp(tempText(r.now.tempC), 96f, tempColor(d), true, Modifier.fillMaxWidth().weight(HERO_WEIGHT))
            if (show.condText) {
                Words(stringResource(wxNameRes(r.now.cond)), 26f, Modifier.fillMaxWidth().weight(LINE_WEIGHT), p.textSecondary)
            }
            if (today != null) Words(minMax(today), 26f, Modifier.fillMaxWidth().weight(LINE_WEIGHT))
            if (d.noPlace) {
                Words(stringResource(R.string.bricks_weather_no_place), 22f, Modifier.fillMaxWidth().weight(LINE_WEIGHT))
            }
            if (d.stale) {
                val stamp = wxStamp(r.fetchedAtMs, d.nowMs, ZoneId.systemDefault())
                val clock = clockParts(stamp.at.hour, stamp.at.minute, d.is24).let { pt -> amPmText("${pt.hours}:${pt.minutes}", pt.pm) }
                val time = wxUpdatedText(stamp, clock, Locale.getDefault())
                Words(stringResource(R.string.bricks_weather_updated, time), 22f, Modifier.fillMaxWidth().weight(LINE_WEIGHT))
            }
        }
    }
}

/** The next hours side by side: the time, the icon, the temperature. */
@Composable
private fun HoursRow(d: WxData, count: Int, modifier: Modifier) {
    val hours = WeatherPick.nextHours(d.r, d.nowMs, count)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (h in hours) {
            val hour = d.localHour(h)
            Cell(hourText(hour, d.is24), h.cond, hour in DAY_HOURS, tempText(h.tempC), tempColor(d), d.stale, Modifier.weight(1f))
        }
    }
}

/** The next hours one under another (the tall sizes). */
@Composable
private fun HoursColumn(d: WxData, count: Int, modifier: Modifier) {
    val hours = WeatherPick.nextHours(d.r, d.nowMs, count)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (h in hours) {
            val hour = d.localHour(h)
            Line(hourText(hour, d.is24), h.cond, hour in DAY_HOURS, tempText(h.tempC), tempColor(d), d.stale, Modifier.weight(1f))
        }
    }
}

/** The days from today side by side: the weekday, the icon, min…max. */
@Composable
private fun DaysRow(d: WxData, count: Int, modifier: Modifier) {
    val names = rememberGrLang().words.weekdays
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (day in WeatherPick.days(d.r, d.nowMs, count)) {
            Cell(names[day.date.dayOfWeek.value - 1], day.cond, true, minMax(day), tempColor(d), d.stale, Modifier.weight(1f))
        }
    }
}

/** The days from today one under another (L). */
@Composable
private fun DaysColumn(d: WxData, count: Int, modifier: Modifier) {
    val names = rememberGrLang().words.weekdays
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (day in WeatherPick.days(d.r, d.nowMs, count)) {
            Line(names[day.date.dayOfWeek.value - 1], day.cond, true, minMax(day), tempColor(d), d.stale, Modifier.weight(1f))
        }
    }
}

@Composable
@Suppress("LongParameterList") // one forecast cell: label, condition, day, value, colour, stale, place
private fun Cell(label: String, cond: WeatherCond, day: Boolean, value: String, color: Color, stale: Boolean, modifier: Modifier) {
    Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Words(label, 22f, Modifier)
        WxIcon(cond, day, Modifier.fillMaxWidth().weight(1f).padding(vertical = 2.dp), color = true, stale = stale)
        Temp(value, 26f, color, false, Modifier)
    }
}

@Composable
@Suppress("LongParameterList") // one forecast line: label, condition, day, value, colour, stale, place
private fun Line(label: String, cond: WeatherCond, day: Boolean, value: String, color: Color, stale: Boolean, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Words(label, 22f, Modifier.weight(1f))
        WxIcon(cond, day, Modifier.fillMaxHeight().aspectRatio(1f).padding(2.dp), color = true, stale = stale)
        Temp(value, 26f, color, false, Modifier.weight(1f).padding(start = 8.dp))
    }
}

private const val LATER_WEIGHT = 1.4f
private const val DAYS_WEIGHT = 0.8f
private const val NOW_WEIGHT_TALL = 1.1f
private const val HERO_WEIGHT = 2.2f
private const val LINE_WEIGHT = 1f
private const val STALE_ICON_ALPHA = 0.55f
