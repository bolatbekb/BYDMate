package com.bydmate.app.ui.home.graphite

import com.bydmate.bricks.TankCurve
import com.bydmate.bricks.tankCurveFor
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

internal data class RangeScale(val ticks: List<Int>)

internal fun rangeScale(totalKm: Int): RangeScale {
    // At most ~7 labels, so a 1 200 km range does not crowd the scale.
    val step = when {
        totalKm >= 2000 -> 500
        totalKm >= 700 -> 200
        totalKm >= 300 -> 100
        totalKm >= 100 -> 50
        else -> 20
    }
    val ticks = mutableListOf(0)
    var t = step
    while (t < totalKm) {
        if (totalKm - t >= 0.5 * step) ticks += t
        t += step
    }
    if (totalKm > 0) ticks += totalKm
    return RangeScale(ticks)
}

/**
 * Indices of the scale labels to draw, given each label's left edge and width. The first and the
 * last always stay; a middle one is dropped when it comes closer than [minGap] to the label kept
 * before it or to the last one.
 */
internal fun visibleTicks(lefts: List<Float>, widths: List<Float>, minGap: Float): List<Int> {
    if (lefts.size <= 2) return lefts.indices.toList()
    val last = lefts.lastIndex
    val kept = mutableListOf(0)
    var prevRight = lefts[0] + widths[0]
    for (i in 1 until last) {
        if (lefts[i] >= prevRight + minGap && lefts[i] + widths[i] <= lefts[last] - minGap) {
            kept += i
            prevRight = lefts[i] + widths[i]
        }
    }
    kept += last
    return kept
}

internal enum class TempKind(val min: Int, val max: Int) {
    OUTSIDE(-30, 50), CABIN(0, 35), BATTERY(-10, 44)
}

internal fun tempFraction(kind: TempKind, c: Int): Float =
    ((c - kind.min).toFloat() / (kind.max - kind.min)).coerceIn(0f, 1f)

/** Health/comfort grade of a reading — drives the bar colour (OK = green, WARN = amber, ALARM = red). */
internal enum class TempGrade { OK, WARN, ALARM }

/**
 * Grade a temperature by comfort (cabin/outside) or battery health. BYD Blade (LFP): charge −10…50 °C,
 * optimum 15–35 °C, charging below 0 °C risks lithium plating (BMS limits/heats) and >45 °C nears the limit —
 * so cool/warm = amber, sub-zero/hot = red; a normal ~14 °C pack stays green.
 */
internal fun tempGrade(kind: TempKind, c: Int): TempGrade = when (kind) {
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
    TempKind.OUTSIDE -> when {
        c < -10 -> TempGrade.ALARM
        c < 5 -> TempGrade.WARN
        c <= 30 -> TempGrade.OK
        c <= 38 -> TempGrade.WARN
        else -> TempGrade.ALARM
    }
}

internal fun outsideNote(c: Int?, lang: GrLang = GrLang.RU): String? = if (c != null && c <= 3) lang.words.ice else null

internal fun cabinNote(acAuto: Boolean?, acOn: Boolean?, acTemp: Int?, lang: GrLang = GrLang.RU): String? {
    if (acOn != true || acTemp == null) return null
    val t = grDec(acTemp.toDouble(), lang = lang) + "°"
    return (if (acAuto == true) lang.words.acAuto else lang.words.climate) + " · $t"
}

/** «Ready» stays as the car shows it. */
internal fun powerChip(powerState: Int?, lang: GrLang = GrLang.RU): String? = when (powerState) {
    2 -> lang.words.powerOn + " · Ready"
    1 -> lang.words.powerOn
    0 -> lang.words.powerOff
    else -> null
}

/** The rpm itself is on the fuel dial, so the chip only says the engine runs. */
internal fun engineChip(rpm: Int?, lang: GrLang = GrLang.RU): String? =
    if (rpm != null && rpm > 0) lang.words.engineRunning else null

internal fun modeChip(driveMode: String?, profile: String?): String? {
    val base = when (driveMode) {
        "EV" -> "EV"
        "HEV" -> "HEV"
        else -> return null
    }
    // Profiles read as the car names them: ECO, NORMAL, SPORT, SNOW…
    return if (profile == null) base else "$base · $profile"
}

internal object ChargeEta {
    fun minutesToFull(charging: Boolean, socPercent: Int?, capacityKwh: Double?, powerKw: Double?): Int? {
        if (!charging || socPercent == null || socPercent >= 100) return null
        if (capacityKwh == null || capacityKwh <= 0.0) return null
        if (powerKw == null || abs(powerKw) < 0.5) return null
        return ceil((100 - socPercent) / 100.0 * capacityKwh / abs(powerKw) * 60).toInt()
    }
}

/** Whole litres in the tank at [percent]: by the learned [curve] for this [tankL], else the linear figure as before. */
internal fun litresFromPercent(percent: Int?, tankL: Double?, curve: TankCurve? = null): Int? {
    if (percent == null || tankL == null) return null
    val c = tankCurveFor(curve, tankL) ?: return (percent / 100.0 * tankL).roundToInt()
    return c.litresAt(percent).roundToInt()
}

/** Longer than the slowest poll (60 s backoff), so a parked car between reads stays online. */
internal const val LIVE_FRESH_MS = 90_000L

/** The car answers ([connected]) and the last snapshot is recent; 0 = never got one. */
internal fun isOnline(connected: Boolean, lastDataAtMs: Long, nowMs: Long): Boolean =
    connected && lastDataAtMs > 0L && nowMs - lastDataAtMs <= LIVE_FRESH_MS
