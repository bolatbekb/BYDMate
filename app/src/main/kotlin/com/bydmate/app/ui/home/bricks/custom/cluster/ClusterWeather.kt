package com.bydmate.app.ui.home.bricks.custom.cluster

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.fork.weather.WeatherLocation
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.bricks.query
import com.bydmate.app.ui.home.bricks.rememberWeatherState
import com.bydmate.app.ui.home.bricks.rememberWxFaceData
import com.bydmate.app.ui.home.bricks.wx.WxFaceData
import com.bydmate.app.ui.home.bricks.wx.hourText
import com.bydmate.app.ui.home.bricks.wx.wxClassicIconRes
import com.bydmate.app.ui.home.bricks.wx.wxNameRes
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.WeatherCond
import com.bydmate.bricks.WeatherIssue
import com.bydmate.bricks.WeatherPick
import com.bydmate.bricks.tempText
import com.bydmate.bricks.wxHourIsDay
import com.bydmate.bricks.wxLocalHour
import java.util.Locale
import kotlin.math.abs

/**
 * The weather under the temperatures (owner 2026-12-07), small and right-aligned: now — the condition's icon,
 * «−4° облачно»; under it today's low and high and the felt temperature when it differs («сегодня −8°…−2° ·
 * ощущ. −8°»); then the next [HOURS] hours, one an hour, each its time over its icon and temperature. A stale
 * report is grey. Without a report: the issue («Нет места…», «Нет связи») or nothing. The place is the
 * app-wide weather location ([WeatherLocation]): a city pins it, cleared follows GPS.
 */
@Composable
internal fun ClusterWeather(modifier: Modifier) {
    val p = SkinState.palette
    val setting by WeatherLocation.state.collectAsStateWithLifecycle()
    val st = rememberWeatherState(setting.query().key)
    val data: WxFaceData? = rememberWxFaceData(st)
    if (data == null) {
        val text = when (st?.issue) {
            WeatherIssue.NO_PLACE -> stringResource(R.string.bricks_weather_no_place)
            WeatherIssue.OFFLINE -> stringResource(R.string.bricks_weather_offline)
            null -> return
        }
        Text(text, modifier, maxLines = 1, overflow = TextOverflow.Ellipsis, style = clusterWords(p.textMuted).copy(fontSize = 12.sp))
        return
    }
    val now = data.now
    val stale = data.stale
    val tempColor = if (stale) p.textMuted else p.textPrimary
    Column(modifier, horizontalAlignment = Alignment.End) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WxIcon(now.cond, now.isDay, NOW_ICON, stale)
            Spacer(Modifier.width(6.dp))
            val line = buildAnnotatedString {
                withStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Light, color = tempColor, fontFamily = numberFamily())) {
                    append(tempText(now.tempC))
                }
                withStyle(SpanStyle(fontSize = 12.sp, color = p.textSecondary)) {
                    append("  " + stringResource(wxNameRes(now.cond)).lowercase(Locale.getDefault()))
                }
            }
            Text(line, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = clusterWords(p.textPrimary))
        }
        val today = remember(data.r, data.nowMs) { WeatherPick.today(data.r, data.nowMs) }
        val day = today?.let { stringResource(R.string.bricks_cluster_today, tempText(it.minC), tempText(it.maxC)) }
        val feels = now.feelsC?.takeIf { abs(it - now.tempC) >= FEELS_MIN_DIFF }?.let {
            stringResource(R.string.bricks_cluster_feels, tempText(it))
        }
        val extras = listOfNotNull(day, feels)
        if (extras.isNotEmpty()) {
            Text(
                extras.joinToString(" · "), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                style = clusterWords(p.textSecondary).copy(fontSize = 11.5.sp),
            )
        }
        val hours = remember(data.r, data.nowMs) { WeatherPick.nextHours(data.r, data.nowMs, HOURS, stepH = 1) }
        if (hours.isNotEmpty()) {
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(HOUR_GAP)) {
                for (h in hours) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            hourText(wxLocalHour(data.r, h.epochSec), data.is24), maxLines = 1, softWrap = false,
                            style = clusterWords(p.textMuted).copy(fontSize = 10.sp),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WxIcon(h.cond, wxHourIsDay(data.r, h), HOUR_ICON, stale)
                            Spacer(Modifier.width(3.dp))
                            Text(tempText(h.tempC), maxLines = 1, softWrap = false, style = clusterNumber(tempColor, 12.sp, FontWeight.Medium))
                        }
                    }
                }
            }
        }
    }
}

/** A weather condition's classic icon: in its colours, grey when the report is [stale]. */
@Composable
private fun WxIcon(cond: WeatherCond, day: Boolean, size: Dp, stale: Boolean) {
    Image(
        painterResource(wxClassicIconRes(cond, day, color = !stale)), null, Modifier.size(size),
        colorFilter = if (stale) ColorFilter.tint(SkinState.palette.textMuted) else null,
    )
}

private val HOUR_ICON = 14.dp
private val NOW_ICON = 24.dp
private val HOUR_GAP = 12.dp
private const val FEELS_MIN_DIFF = 1.0
private const val HOURS = 4
