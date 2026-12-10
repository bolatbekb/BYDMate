package com.bydmate.app.ui.home.graphite

import com.bydmate.bricks.TankCurve
import com.bydmate.bricks.tankCurveFor
import kotlin.math.roundToInt

internal fun outsideNote(c: Int?, lang: GrLang = GrLang.RU): String? = if (c != null && c <= 3) lang.words.ice else null

internal fun cabinNote(acAuto: Boolean?, acOn: Boolean?, acTemp: Int?, lang: GrLang = GrLang.RU): String? {
    if (acOn != true || acTemp == null) return null
    val t = grDec(acTemp.toDouble(), lang = lang) + "°"
    return (if (acAuto == true) lang.words.acAuto else lang.words.climate) + " · $t"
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
