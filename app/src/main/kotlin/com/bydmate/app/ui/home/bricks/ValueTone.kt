@file:Suppress("MatchingDeclarationName") // the file holds Tone and its helpers

package com.bydmate.app.ui.home.bricks

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.TempLevel
import com.bydmate.bricks.TempScale
import com.bydmate.bricks.Thresholds

/** The colour a metric's value text takes, apart from its usual one. */
internal enum class Tone { ALARM, WARN, COLD, WARM, HOT }

private val COLD_BLUE = Color(0xFF4DA3FF)

/** Fixed, not the skin's accentOrange: on several skins that is amber (like WARN) or near the text colour. */
private val WARM_ORANGE = Color(0xFFFB923C)

/**
 * The tone of [v] for [key]: the brick's own rule (a [Thresholds] with a warn or an alarm limit) decides
 * alone (rules judge numbers and ranges only, so a multi value ignores one); without one, and with [colorful] on, the fixed temperature scale does. Null is the usual colour.
 */
internal fun valueTone(key: String, thresholds: Thresholds?, v: MetricValue?, colorful: Boolean): Tone? {
    val hasRule = thresholds != null && (thresholds.warn != null || thresholds.alarm != null)
    if (hasRule && v !is MetricValue.Multi) {
        return when (thresholdLevel(thresholds, v)) {
            Level.ALARM -> Tone.ALARM
            Level.WARN -> Tone.WARN
            Level.OK -> null
        }
    }
    if (!colorful) return null
    return when (TempScale.level(key, v)) {
        TempLevel.COLD -> Tone.COLD
        TempLevel.WARM -> Tone.WARM
        TempLevel.HOT -> Tone.HOT
        TempLevel.NORMAL, null -> null
    }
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
