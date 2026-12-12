@file:Suppress("MatchingDeclarationName") // the file holds Tone and its helpers

package com.bydmate.app.ui.home.bricks

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.bydmate.app.ui.home.common.TempKind
import com.bydmate.app.ui.home.common.tempGradeColor
import com.bydmate.app.ui.home.common.tempTone
import com.bydmate.app.ui.skin.isLight
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Thresholds
import kotlin.math.abs
import kotlin.math.roundToInt

/** The colour a metric's value text takes, apart from its usual one. */
internal enum class Tone { ALARM, WARN, COLD, WARM, HOT }

private val COLD_BLUE = Color(0xFF4DA3FF)

/** Fixed, not the skin's accentOrange: on several skins that is amber (like WARN) or near the text colour. */
private val WARM_ORANGE = Color(0xFFFB923C)

/** The shared thermometer kind a temperature metric is coloured by, or null for a non-temperature metric. */
internal fun tempKindOf(key: String): TempKind? = when (key) {
    "climate.outside" -> TempKind.OUTSIDE
    "climate.inside" -> TempKind.CABIN
    "bat.temp", "bat.diagProbes" -> TempKind.BATTERY
    "drive.motorTempF", "drive.motorTempR", "drive.invTempF", "drive.invTempR" -> TempKind.MOTOR
    "phev.coolant" -> TempKind.COOLANT
    "tyre.temp" -> TempKind.TYRE
    else -> null
}

/**
 * The thermometer colour of a temperature metric's reading — the reading furthest from its comfort band, so a
 * hot tyre or a cold pack stands out — or null for a non-temperature metric or no reading; deeper on a light scheme
 * (TempColors). The user's
 * own [Thresholds] rule is layered on top by [metricColor].
 */
internal fun tempMetricColor(key: String, v: MetricValue?): Color? {
    val kind = tempKindOf(key) ?: return null
    val xs: List<Double> = when (v) {
        is MetricValue.Num -> listOf(v.v)
        is MetricValue.Span -> if (v.min == null && v.max == null) listOfNotNull(v.avg) else listOfNotNull(v.min, v.max)
        is MetricValue.Multi -> v.v.filterNotNull()
        else -> emptyList()
    }
    val pick = xs.maxByOrNull { abs(tempTone(kind, it.roundToInt())) } ?: return null
    return tempGradeColor(kind, pick.roundToInt(), light = SkinState.palette.isLight)
}

/**
 * The colour a metric's value text takes: the brick's own rule (a [Thresholds] with a warn or an alarm limit)
 * decides alone (rules judge numbers and ranges only, so a multi value ignores one); without one, and with
 * [colorful] on, a temperature metric takes the shared blue → green → red thermometer. Null is the usual colour.
 */
@Composable
internal fun metricColor(key: String, thresholds: Thresholds?, v: MetricValue?, colorful: Boolean): Color? {
    val hasRule = thresholds != null && (thresholds.warn != null || thresholds.alarm != null)
    if (hasRule && v !is MetricValue.Multi) {
        return toneColor(
            when (thresholdLevel(thresholds, v)) {
                Level.ALARM -> Tone.ALARM
                Level.WARN -> Tone.WARN
                Level.OK -> null
            },
        )
    }
    if (!colorful) return null
    return tempMetricColor(key, v)
}

@Composable
internal fun toneColor(t: Tone?): Color? {
    val p = SkinState.palette
    return when (t) {
        Tone.ALARM, Tone.HOT -> p.socRed
        Tone.WARN -> p.socYellow
        Tone.COLD -> COLD_BLUE
        Tone.WARM -> WARM_ORANGE
        null -> null
    }
}
