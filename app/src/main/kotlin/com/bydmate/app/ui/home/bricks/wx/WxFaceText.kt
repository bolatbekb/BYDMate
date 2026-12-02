package com.bydmate.app.ui.home.bricks.wx

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.bydmate.app.R
import com.bydmate.bricks.UvLevel
import com.bydmate.bricks.WeatherReport
import com.bydmate.bricks.WxAlert
import com.bydmate.bricks.wxLocalHour

/*
 * Which words the weather face shows, as plain data (tested without Compose); the face resolves them.
 */

/** A string resource and its arguments (at most two); an argument may itself be a [WxRes] or a [WxHourArg]. */
internal data class WxRes(@StringRes val id: Int, val args: List<Any> = emptyList())

/** An hour of the day, written as the system clock is set («15:00», «3 PM»). */
internal data class WxHourArg(val hour: Int, val is24: Boolean)

/** The chip text of [a]; a storm's end is the local hour at the report's place. */
internal fun wxAlertText(a: WxAlert, r: WeatherReport, is24: Boolean): WxRes = when (a) {
    is WxAlert.Storm -> WxRes(R.string.bricks_wx_storm_until, listOf(WxHourArg(wxLocalHour(r, a.untilEpochSec), is24)))
    WxAlert.Ice -> WxRes(R.string.bricks_wx_ice)
    WxAlert.Frost -> WxRes(R.string.bricks_wx_frost)
    is WxAlert.Precip -> WxRes(R.string.bricks_wx_precip, listOf(a.pct))
    is WxAlert.Gusts -> WxRes(R.string.bricks_wx_gusts, listOf(a.ms))
    is WxAlert.Uv -> WxRes(R.string.bricks_wx_uv, listOf(a.index, WxRes(uvNameRes(a.level))))
}

@StringRes
internal fun uvNameRes(l: UvLevel): Int = when (l) {
    UvLevel.MODERATE -> R.string.bricks_wx_uv_moderate
    UvLevel.HIGH -> R.string.bricks_wx_uv_high
    UvLevel.VERY_HIGH -> R.string.bricks_wx_uv_very_high
    UvLevel.EXTREME -> R.string.bricks_wx_uv_extreme
}

/** [this] in the app's language. */
@Composable
internal fun WxRes.text(): String {
    val resolved = args.map { a ->
        when (a) {
            is WxRes -> a.text()
            is WxHourArg -> hourText(a.hour, a.is24)
            else -> a
        }
    }
    // at most two arguments: no spread copy
    return when (resolved.size) {
        0 -> stringResource(id)
        1 -> stringResource(id, resolved[0])
        else -> stringResource(id, resolved[0], resolved[1])
    }
}

/** A small line under the condition. */
internal enum class WxNote { NO_PLACE, UPDATED, FEELS }

/**
 * The small lines of [d], at most [max]: «Нет места…» then «Обновлено …» (a stale report) come first; only
 * without them, and with [feels], «Ощущается как N°» when the «now» has it.
 */
internal fun wxNotes(d: WxFaceData, max: Int, feels: Boolean): List<WxNote> {
    val status = listOfNotNull(WxNote.NO_PLACE.takeIf { d.noPlace }, WxNote.UPDATED.takeIf { d.stale })
    val lines = when {
        status.isNotEmpty() -> status
        feels && d.now.feelsC != null -> listOf(WxNote.FEELS)
        else -> emptyList()
    }
    return lines.take(max.coerceAtLeast(0))
}
