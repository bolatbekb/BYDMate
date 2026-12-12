package com.bydmate.app.ui.home.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Shared temperature colouring for all fork home themes (graphite, cdrive, layers, kenwood, onkyo) and the
 * «Моя панель» bricks. One source of truth so the thermometer reads the same everywhere.
 *
 * Each reading gets a continuous blue → green → red colour: cold is blue, hot is red, and each kind has its
 * own comfortable band that sits green in the middle — so the colour is calibrated to what is good for THAT
 * reading, not to one absolute scale. A cold pack therefore reads blue (not red): it is a thermometer, the
 * «ice ≤ 3 °C» note still carries the hard warning.
 *
 * ── TUNING ─────────────────────────────────────────────────────────────────────
 * Everything adjustable is in THIS file: the four numbers on each [TempKind] row and the gradient colour
 * stops in [TempColors]. Nothing about temperature colour is hardcoded elsewhere. To retune one thermometer,
 * edit the four °C numbers on its row:
 *   • coldEnd            — fully blue at or below this °C;
 *   • comfLow..comfHigh  — the green «comfortable» band;
 *   • hotEnd             — fully red at or above this °C;
 *   • in between the colour ramps through the [TempColors] gradient (blue → green → amber → red).
 * To recolour every thermometer at once, edit [TempColors.stops].
 */
enum class TempKind(val coldEnd: Int, val comfLow: Int, val comfHigh: Int, val hotEnd: Int) {
    OUTSIDE(coldEnd = -15, comfLow = 12, comfHigh = 24, hotEnd = 40), // outdoor weather: mild 12–24 is green
    CABIN(coldEnd = 2, comfLow = 18, comfHigh = 25, hotEnd = 36), // cabin comfort 18–25
    BATTERY(coldEnd = -10, comfLow = 15, comfHigh = 35, hotEnd = 50), // BYD Blade LFP optimum 15–35
    MOTOR(coldEnd = 10, comfLow = 40, comfHigh = 95, hotEnd = 118), // motor + inverter: operating 40–95
    COOLANT(coldEnd = 20, comfLow = 80, comfHigh = 100, hotEnd = 114), // engine coolant: warmed-up 80–100
    TYRE(coldEnd = -5, comfLow = 10, comfHigh = 45, hotEnd = 80), // tyre: normal 10–45
}

/** Position of a reading on its thermometer (coldEnd..hotEnd), 0..1 — for a bar fill. */
fun tempFraction(kind: TempKind, c: Int): Float =
    ((c - kind.coldEnd).toFloat() / (kind.hotEnd - kind.coldEnd)).coerceIn(0f, 1f)

/**
 * How far a reading is from its comfortable band, −1..+1: −1 = at the cold end (blue), 0 = within the
 * comfortable band (green), +1 = at the hot end (red). Linear on each side of the band.
 */
fun tempTone(kind: TempKind, c: Int): Float = when {
    c <= kind.comfLow -> -((kind.comfLow - c).toFloat() / (kind.comfLow - kind.coldEnd)).coerceIn(0f, 1f)
    c >= kind.comfHigh -> ((c - kind.comfHigh).toFloat() / (kind.hotEnd - kind.comfHigh)).coerceIn(0f, 1f)
    else -> 0f
}

/**
 * The blue → green → red thermometer gradient, indexed by tone (−1..+1): deep blue, blue, green, amber, red.
 * The other themes use these colours directly; Graphite feeds the same tone through its own scheme.
 */
object TempColors {
    private val stops = listOf(
        -1.0f to Color(0xFF2F62C8), // deep blue — coldest
        -0.5f to Color(0xFF5AA2FF), // blue — cold
        0.0f to Color(0xFF7BC47F),  // green — comfortable
        0.5f to Color(0xFFF2B45C),  // amber — warm
        1.0f to Color(0xFFEE6A4D),  // red — hottest
    )

    /**
     * The same thermometer for a light scheme's white card (2026-12-12): the pale green, amber and blue above read at
     * 2:1 there; these are deeper (about 4:1 and up).
     */
    private val lightStops = listOf(
        -1.0f to Color(0xFF1D4FB0), // deep blue — coldest
        -0.5f to Color(0xFF2366D1), // blue — cold
        0.0f to Color(0xFF23893F),  // green — comfortable
        0.5f to Color(0xFFB87300),  // amber — warm
        1.0f to Color(0xFFCC3B1F),  // red — hottest
    )

    fun of(tone: Float, light: Boolean = false): Color {
        val stops = if (light) lightStops else stops
        val t = tone.coerceIn(-1f, 1f)
        for (i in 0 until stops.size - 1) {
            val (lo, loColor) = stops[i]
            val (hi, hiColor) = stops[i + 1]
            if (t <= hi) return lerp(loColor, hiColor, ((t - lo) / (hi - lo)).coerceIn(0f, 1f))
        }
        return stops.last().second
    }
}

/** Thermometer colour for a reading, or null when the value is unknown (so a caller can keep its own default). */
fun tempGradeColor(kind: TempKind, c: Int?, light: Boolean = false): Color? = c?.let { TempColors.of(tempTone(kind, it), light) }
