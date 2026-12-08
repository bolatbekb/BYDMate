@file:Suppress("TooManyFunctions") // the cluster's small pure helpers, one per value or text

package com.bydmate.app.ui.home.bricks.custom.cluster

import androidx.compose.ui.graphics.Color
import com.bydmate.app.ui.home.bricks.tempMetricColor
import com.bydmate.bricks.APPROX_MARK
import com.bydmate.bricks.MetricValue
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** A finite number of [key] in [values]; null for anything else (no value, not a number, NaN). */
internal fun clusterNum(values: Map<String, MetricValue?>, key: String): Double? =
    (values[key] as? MetricValue.Num)?.v?.takeIf { it.isFinite() }

/** The pack's temperature: its average, else its hottest, else its coldest cell (or a plain number). */
internal fun clusterPackTemp(v: MetricValue?): Double? = when (v) {
    is MetricValue.Span -> v.avg ?: v.max ?: v.min
    is MetricValue.Num -> v.v
    else -> null
}?.takeIf { it.isFinite() }

/** Revs as their magnitude (a motor turning backwards reads negative on some cars), null without a value. */
internal fun clusterRpm(values: Map<String, MetricValue?>, key: String): Double? = clusterNum(values, key)?.let { abs(it) }

/** How many of [count] segments a [share] (0..1) lights: none at zero, at least one above it. */
internal fun clusterLit(share: Float, count: Int): Int {
    if (count <= 0 || share.isNaN() || share <= 0f) return 0
    return (share * count).roundToInt().coerceIn(1, count)
}

/** Revs as the cluster writes them: to the nearest ten, grouped («4 120»); «—» without a value. */
internal fun clusterRpmText(rpm: Double?, locale: Locale = Locale.getDefault()): String {
    if (rpm == null || !rpm.isFinite()) return CLUSTER_DASH
    return NumberFormat.getIntegerInstance(locale).format((rpm / RPM_STEP).roundToInt() * RPM_STEP.toInt())
}

/** A whole number (km, %), «—» without one. */
internal fun clusterInt(v: Double?): String = v?.takeIf { it.isFinite() }?.roundToInt()?.toString() ?: CLUSTER_DASH

/**
 * What still fits, as the strip writes it after the percent: «+18,4 кВт·ч», an estimate «≈+26 л» (the mark
 * stays in front). [text] is the metric's own text ([com.bydmate.app.ui.home.bricks.metricText]).
 */
internal fun clusterToFull(text: String): String? {
    if (text.isBlank() || text == CLUSTER_DASH) return null
    return if (text.startsWith(APPROX_MARK)) APPROX_MARK + "+" + text.removePrefix(APPROX_MARK) else "+$text"
}

/** A level's badge (owner 2026-12-07): «59 % (+18,4 кВт·ч)» — the percent, then what still fits ([clusterToFull]). */
internal fun clusterBadge(pct: Double?, toFull: String?): String =
    clusterInt(pct).let { if (pct != null && pct.isFinite()) "$it %" else it } + (toFull?.let { " ($it)" } ?: "")

/** A temperature's colour on the shared thermometer every skin uses ([tempMetricColor]); null without a reading. */
internal fun clusterTempColor(key: String, c: Double?): Color? =
    c?.takeIf { it.isFinite() }?.let { tempMetricColor(key, MetricValue.Num(it)) }

/**
 * The alpha of the [k]th of [count] echo arcs (1 nearest the ring): fainter further out; with a [phase] (0..1 of
 * the wave's round, null: no wave) the arc the wave passes brightens, the wave running from the ring outwards and
 * a little past the last arc, so each round ends dark before the next. Never above [ECHO_MAX_ALPHA].
 */
internal fun clusterEchoAlpha(k: Int, count: Int, phase: Float?): Float {
    if (k < 1 || count < 1) return 0f
    val base = ECHO_BASE_ALPHA / k
    if (phase == null || phase.isNaN()) return base
    val at = phase.coerceIn(0f, 1f) * (count + ECHO_WAVE_TAIL) - ECHO_WAVE_LEAD
    val boost = (1f - abs(at - k)).coerceAtLeast(0f)
    return (base * (ECHO_REST + ECHO_LIFT * boost)).coerceAtMost(ECHO_MAX_ALPHA)
}

internal const val ECHO_MAX_ALPHA = 0.6f
private const val ECHO_BASE_ALPHA = 0.32f
private const val ECHO_REST = 0.55f
private const val ECHO_LIFT = 1.6f
private const val ECHO_WAVE_TAIL = 2f
private const val ECHO_WAVE_LEAD = 0.5f

internal const val CLUSTER_DASH = "—"

/** The energy mode the cluster marks on the engine's dial. */
internal enum class EnergyMode { EV, PHEV }

/** «phev.mode» (1, 2 = EV, 3 = the engine may run) as the cluster's mark; anything else, nothing. */
internal fun clusterEnergyMode(v: MetricValue?): EnergyMode? = when ((v as? MetricValue.Code)?.v) {
    1, 2 -> EnergyMode.EV
    3 -> EnergyMode.PHEV
    else -> null
}
private const val RPM_STEP = 10.0
