package com.bydmate.app.ui.home.common

import androidx.compose.ui.graphics.Color

/**
 * Shared temperature health grading for all fork home themes (graphite, cdrive, layers, kenwood, onkyo).
 * One source of truth so «green = OK, amber = watch, red = alarm» stays uniform across the themes.
 *
 * Battery bands come from the BYD Blade (LFP) datasheet: charge −10…50 °C, optimum 15–35 °C; charging below
 * 0 °C risks lithium plating (the BMS limits current / heats the pack) and above ~45 °C nears the charge
 * limit. So sub-zero / hot = red, cool / warm = amber, and a normal ~14 °C pack stays green.
 */
enum class TempKind(val min: Int, val max: Int) {
    OUTSIDE(-30, 50), CABIN(0, 35), BATTERY(-10, 44)
}

/** Position of a reading on its [TempKind] scale, 0..1 — for a bar fill. */
fun tempFraction(kind: TempKind, c: Int): Float =
    ((c - kind.min).toFloat() / (kind.max - kind.min)).coerceIn(0f, 1f)

/** Health / comfort grade of a reading. */
enum class TempGrade { OK, WARN, ALARM }

fun tempGrade(kind: TempKind, c: Int): TempGrade = when (kind) {
    TempKind.BATTERY -> when {
        c < 0 -> TempGrade.ALARM
        c < 10 -> TempGrade.WARN
        c <= 35 -> TempGrade.OK
        c <= 45 -> TempGrade.WARN
        else -> TempGrade.ALARM
    }
    TempKind.CABIN -> when {
        c < 10 -> TempGrade.ALARM
        c < 18 -> TempGrade.WARN
        c <= 26 -> TempGrade.OK
        c <= 30 -> TempGrade.WARN
        else -> TempGrade.ALARM
    }
    // Outside is weather, not a car-health signal: green only for the mild band, cold trends to amber
    // (near-freezing deserves attention even above the ≤3 °C ice note), sub-zero / heat go red.
    TempKind.OUTSIDE -> when {
        c < 0 -> TempGrade.ALARM
        c < 12 -> TempGrade.WARN
        c <= 28 -> TempGrade.OK
        c <= 36 -> TempGrade.WARN
        else -> TempGrade.ALARM
    }
}

/**
 * Shared green / amber / red for dark-theme temperature readouts (matches the Graphite default scheme).
 * Graphite itself maps the grade onto its per-scheme electric/fuel/heat; the other themes use this triple.
 */
object TempColors {
    val ok = Color(0xFF7BC47F)
    val warn = Color(0xFFF2B45C)
    val alarm = Color(0xFFF08A64)
    fun of(grade: TempGrade): Color = when (grade) {
        TempGrade.OK -> ok
        TempGrade.WARN -> warn
        TempGrade.ALARM -> alarm
    }
}

/** Grade colour for a reading, or null when the value is unknown (so a caller can keep its own default). */
fun tempGradeColor(kind: TempKind, c: Int?): Color? = c?.let { TempColors.of(tempGrade(kind, it)) }
