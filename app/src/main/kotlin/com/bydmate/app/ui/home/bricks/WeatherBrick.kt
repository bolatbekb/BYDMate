package com.bydmate.app.ui.home.bricks

import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.weather.WeatherLocation
import com.bydmate.app.fork.weather.WeatherRuntime
import com.bydmate.app.ui.home.bricks.wx.WX_MUTED
import com.bydmate.app.ui.home.bricks.wx.WxArtIcon
import com.bydmate.app.ui.home.bricks.wx.WxFaceData
import com.bydmate.app.ui.home.bricks.wx.WxGlowLayer
import com.bydmate.app.ui.home.bricks.wx.WxMockFace
import com.bydmate.app.ui.home.bricks.wx.wxClassicIconRes
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.skin.family
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.profile
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.WeatherCond
import com.bydmate.bricks.WeatherExtra
import com.bydmate.bricks.WeatherIcons
import com.bydmate.bricks.WeatherIssue
import com.bydmate.bricks.query
import com.bydmate.bricks.WeatherSchedule
import com.bydmate.bricks.WeatherState
import com.bydmate.bricks.WxArt
import com.bydmate.bricks.shape
import com.bydmate.bricks.sizeOf
import com.bydmate.bricks.wxArrangement
import com.bydmate.bricks.wxMood
import com.bydmate.bricks.wxNowAt
import java.time.ZoneId

/**
 * «Погода» (rulings 18, 19, 21; owner's mockups 2026-12-02): the brick's place (GPS, else its city), drawn
 * as the mockup face ([WxMockFace]) laid out for its size over the weather glow ([WxGlowLayer]). Without a
 * report, the issue («Нет места…», «Нет связи») or «—»; a stale report has muted temperatures and its
 * fetch time. The icons are the brick's choice ([WeatherExtra.ICONS]: animated or classic). Recomposes once
 * a minute and on a new state.
 */
@Composable
fun WeatherBrick(instance: BrickInstance) {
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val settings = remember(instance.settings.extra) { WeatherExtra.read(instance.settings.extra) }
    val setting by WeatherLocation.state.collectAsStateWithLifecycle()
    val st = rememberWeatherState(setting.query().key)
    val data = rememberWxFaceData(st)
    val font = LocalBrickSkin.current.text.family()
    BrickCard {
        if (data == null) {
            val pad = if (size.shape == SizeShape.TINY) 8.dp else 14.dp
            Box(Modifier.fillMaxSize().padding(pad)) { WxEmpty(size.shape, st?.issue, icons = settings.icons) }
        } else {
            val arrangement = wxArrangement(size)
            Box(Modifier.fillMaxSize()) {
                WxGlowLayer(wxMood(data.now.cond, data.now.isDay), Modifier.matchParentSize(), arrangement)
                WxMockFace(
                    data, arrangement, font, Modifier.fillMaxSize(), rowCondition = size.profile.weatherRowCondition,
                    icons = settings.icons,
                )
            }
        }
    }
}

/** The weather state of the query [key] in [WeatherRuntime] (the «Погода» brick, the Graphite weather card). */
@Composable
internal fun rememberWeatherState(key: String): WeatherState? {
    val states by WeatherRuntime.state.collectAsStateWithLifecycle()
    return states[key]
}

/**
 * What the weather face shows of [st], re-read once a minute (the time, the system 12/24-hour setting,
 * staleness); null without a report.
 */
@Composable
internal fun rememberWxFaceData(st: WeatherState?): WxFaceData? {
    val minute by rememberMinuteNow()
    val context = LocalContext.current
    val is24 = remember(minute, context) { DateFormat.is24HourFormat(context) }
    val nowMs = remember(minute) { minute.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    return remember(st, nowMs, is24) { wxFaceData(st, nowMs, is24) }
}

/**
 * The face data of [st] at [nowMs]: stale after [WeatherSchedule.stale], «no place» from its issue, «now» by
 * [wxNowAt] (a stale report's forecast hour); null without a report.
 */
internal fun wxFaceData(st: WeatherState?, nowMs: Long, is24: Boolean): WxFaceData? {
    val report = st?.report ?: return null
    return WxFaceData(
        report, nowMs, is24, WeatherSchedule.stale(report, nowMs), st.issue == WeatherIssue.NO_PLACE,
        wxNowAt(report, nowMs, WeatherSchedule.STALE_MS),
    )
}

/**
 * No report yet: the grey cloud and the issue, or «—» while the first answer is on its way. [font]: the
 * home's text font (the bricks' skin by default; the Graphite home passes its own); [minText] the smallest
 * text it may shrink to (FitText px); [icons]: the still art cloud, or the classic «unknown» icon in grey.
 */
@Composable
internal fun WxEmpty(
    shape: SizeShape, issue: WeatherIssue?, font: FontFamily? = LocalBrickSkin.current.text.family(), minText: Float = 12f,
    icons: WeatherIcons = WeatherIcons.ANIMATED,
) {
    val text = when {
        shape == SizeShape.TINY || issue == null -> DASH
        issue == WeatherIssue.NO_PLACE -> stringResource(R.string.bricks_weather_no_place)
        else -> stringResource(R.string.bricks_weather_offline)
    }
    val name = stringResource(R.string.bricks_wx_unknown)
    val icon = Modifier.semantics { contentDescription = name }
    val style = TextStyle(color = WX_MUTED, fontWeight = FontWeight.Medium, fontFamily = font)
    if (shape == SizeShape.ROW) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            EmptyIcon(icons, icon.fillMaxHeight().aspectRatio(1f))
            FitText(text, style, maxSize = 26f, minSize = minText, modifier = Modifier.weight(1f).padding(start = 10.dp))
        }
    } else {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            EmptyIcon(icons, icon.fillMaxWidth().weight(1f))
            FitText(text, style, maxSize = 26f, minSize = minText, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** «Нет данных → облако серое» (spec): the still cloud, faded; classic: the «unknown» icon in the muted colour. */
@Composable
private fun EmptyIcon(icons: WeatherIcons, modifier: Modifier) {
    if (icons == WeatherIcons.CLASSIC) {
        Image(
            painterResource(wxClassicIconRes(WeatherCond.UNKNOWN, day = true, color = false)),
            contentDescription = null,
            modifier = modifier,
            colorFilter = ColorFilter.tint(WX_MUTED),
        )
    } else {
        WxArtIcon(WxArt.CLOUD, false, modifier, EMPTY_ICON_ALPHA)
    }
}


private const val EMPTY_ICON_ALPHA = 0.55f
