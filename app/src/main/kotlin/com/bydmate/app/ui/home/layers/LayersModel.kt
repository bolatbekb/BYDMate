package com.bydmate.app.ui.home.layers

import com.bydmate.app.fork.range.usableCapacityKwh
import com.bydmate.bricks.TankCurve
import com.bydmate.bricks.tankApproxMark
import com.bydmate.bricks.tankCurveFor
import com.bydmate.bricks.tankLitres
import java.util.Locale
import kotlin.math.roundToInt

/** Pure helpers of the «Слои» home: energy in the pack and the tank, the texts by the objects. */
internal object LayersModel {
    /** Number of scale labels by the tank: one by every odd slice of the 12. */
    const val TANK_LABELS = 6

    /** A full tank: its litres are the tank volume, never an estimate. */
    private const val FULL_PCT = 100

    /**
     * kWh in the pack: the BMS figure when it reports one (already the real energy — SoH not applied),
     * else charge × the SoH-adjusted usable capacity; null without either.
     */
    fun kwhHeld(remainKwh: Double?, socPercent: Int?, capacityKwh: Double?, sohPct: Double? = null): Double? {
        remainKwh?.takeIf { it.isFinite() && it > 0.0 }?.let { return capacityKwh?.let { c -> it.coerceAtMost(c) } ?: it }
        val usable = usableCapacityKwh(capacityKwh, sohPct) ?: return null
        if (socPercent == null) return null
        return usable * socPercent.coerceIn(0, 100) / 100.0
    }

    /**
     * What is missing to full, never below zero: [held] against the SoH-adjusted usable capacity,
     * the same basis as [kwhHeld]'s estimate — else a worn pack shows a non-zero «to full» at 100 %
     * ([capacity] × (1 − SoH)). No [sohPct] (or a degenerate capacity) keeps the plain [capacity],
     * so the tank caller (litres, no wear) is unchanged.
     */
    fun toFull(held: Double?, capacity: Double?, sohPct: Double? = null): Double? {
        if (held == null || capacity == null) return null
        val usable = usableCapacityKwh(capacity, sohPct) ?: capacity
        return (usable - held).coerceAtLeast(0.0)
    }

    /** Litres in the tank at [percent] of [tankL]: by the learned [curve], linear without one. */
    fun litres(percent: Int?, tankL: Double?, curve: TankCurve? = null): Double? = tankLitres(percent, tankL, curve)

    /**
     * The labels by the odd slices, bottom up: litres at the top of slices 2, 4 … 12 of [tankL] (by the learned
     * [curve] when there is one for this tank, «≈» where it is not yet confident), or the percentage when the
     * tank size is unknown.
     */
    fun tankScale(tankL: Double?, litre: String, curve: TankCurve? = null): List<String> {
        val c = tankCurveFor(curve, tankL)
        return List(TANK_LABELS) { i ->
            val slices = (i + 1) * 2
            when {
                c != null -> {
                    val exact = slices * 100.0 / 12
                    val pct = exact.roundToInt()
                    // «≈» where the curve is not yet confident; full is the tank volume itself
                    val mark = if (pct < FULL_PCT) tankApproxMark(pct, tankL, c) else ""
                    // litres at the slice's own fractional %: on day one (linear) the old label to the litre
                    "$mark${c.litresAt(exact).roundToInt()} $litre"
                }
                tankL != null && tankL > 0.0 -> "${(tankL * slices / 12).roundToInt()} $litre"
                else -> "${slices * 100 / 12} %"
            }
        }
    }

    /** "18,8" in the app language's decimal mark; a dash when unknown. */
    fun dec1(v: Double?, locale: Locale = Locale.getDefault()): String =
        v?.let { String.format(locale, "%.1f", it) } ?: "—"

    /** "1 850": groups of three split by a thin space (U+2009). */
    fun rpm(v: Int?): String = v?.let { String.format(Locale.US, "%,d", it).replace(',', '\u2009') } ?: "—"

    /** Share of a gauge, 0..1. */
    fun share(v: Int?, max: Int): Float = if (v == null || max <= 0) 0f else (v.toFloat() / max).coerceIn(0f, 1f)
}
