package com.bydmate.app.fork.tank.ui

import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.bricks.TankCurve
import java.util.Locale

internal const val BINS = 10
internal const val BIN_PCT = 10

/** The block shows on a PHEV with a tank volume set (a positive number in the «Мой автомобиль» field). */
internal fun tankBlockShows(kind: VehicleKind, tankText: String): Boolean =
    kind == VehicleKind.HYBRID && (tankText.replace(',', '.').toDoubleOrNull()?.let { it.isFinite() && it > 0.0 } == true)

/** What the block's header says: still collecting, or the points and the accuracy (±litres, one decimal). */
internal sealed interface TankCurveStatus {
    data object Collecting : TankCurveStatus
    data class Ready(val points: Int, val accuracy: String) : TankCurveStatus
}

/** No curve yet or a curve without a single observation → collecting; else the stats in [locale]'s decimals. */
internal fun tankCurveStatus(curve: TankCurve?, locale: Locale): TankCurveStatus =
    if (curve == null || curve.points <= 0) {
        TankCurveStatus.Collecting
    } else {
        TankCurveStatus.Ready(curve.points, litresText(curve.rmsL, locale))
    }

/** Litres to one decimal with [locale]'s separator (the tank axis drops a «,0»). */
internal fun litresText(litres: Double, locale: Locale, trimWhole: Boolean = false): String {
    val v = if (litres.isFinite()) litres else 0.0
    val text = String.format(locale, "%.1f", v)
    val zero = String.format(locale, "%.1f", 0.0).drop(1) // the separator and «0»
    return if (trimWhole && text.endsWith(zero)) text.dropLast(zero.length) else text
}

/** One bin of the curve in plot coordinates (y grows down); [confident] false → drawn dimmed. */
internal data class ChartSeg(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val confident: Boolean)

/**
 * The curve's 10 bins as segments between the bin edges in a [w] × [h] plot: x = % of [w], y = litres at
 * that % as a share of the tank, from the bottom.
 */
internal fun curveSegments(curve: TankCurve, w: Float, h: Float): List<ChartSeg> = List(BINS) { i ->
    val a = i * BIN_PCT
    val b = a + BIN_PCT
    ChartSeg(xAt(a, w), yAt(curve.litresAt(a), curve.tankL, h), xAt(b, w), yAt(curve.litresAt(b), curve.tankL, h), curve.confidentAt(a))
}

internal fun xAt(pct: Int, w: Float): Float = pct.coerceIn(0, 100) / 100f * w

internal fun yAt(litres: Double, tankL: Double, h: Float): Float {
    val share = if (tankL > 0.0 && litres.isFinite()) (litres / tankL).toFloat().coerceIn(0f, 1f) else 0f
    return h - share * h
}
