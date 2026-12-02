package com.bydmate.bricks

import kotlin.math.abs
import kotlin.math.sqrt

private const val BINS = 10
private const val BIN_PCT = 10
private const val MIN_DELTA_PCT = 5
private const val CONFIDENT_COUNT = 3
private const val PRIOR_WEIGHT = 0.5
private const val MIN_BIN_SHARE = 0.2
private const val FULL_PCT = 100.0
private const val CONFIDENT_MAX_SPAN_PCT = 30
private const val CONFIDENT_MIN_COVER = 0.5

/**
 * One observation of the tank: between [fromPct] and [toPct] (order irrelevant) there are [litres] (> 0),
 * known with [weight] (refuel by receipt 3, trip by the car's counter 1).
 */
data class TankObs(val fromPct: Int, val toPct: Int, val litres: Double, val weight: Double)

/**
 * Litres by tank %: [binLitres] in each of the 10 bins of 10 % (sum = [tankL]); [binCount] narrow observations
 * (span ≤ 30 %) covering at least half of each bin — the evidence behind its confidence; [rmsL] weighted RMS
 * of the observations' residuals; [points] usable observations in total (wide ones included: the fit uses all).
 */
class TankCurve(
    val tankL: Double,
    val binLitres: List<Double>,
    val binCount: List<Int>,
    val rmsL: Double,
    val points: Int = 0,
) {
    /** Litres in the tank at [pct]: the full bins below plus the covered fraction of its bin. */
    fun litresAt(pct: Int): Double = litresAt(pct.toDouble())

    /** Litres in the tank at a fractional [pct], interpolated within its bin. */
    fun litresAt(pct: Double): Double {
        // the ends are exact: a sum of the bins can land a few ULPs off the tank, and «до полного» shows «-0»
        if (pct.isNaN() || pct <= 0.0) return 0.0
        if (pct >= FULL_PCT) return tankL
        val full = (pct / BIN_PCT).toInt()
        return binLitres.take(full).sum() + binLitres[full] * (pct - full * BIN_PCT) / BIN_PCT
    }

    /** True when the bin holding [pct] is covered by at least 3 narrow observations (see [binCount]). */
    fun confidentAt(pct: Int): Boolean = binCount[binOf(pct)] >= CONFIDENT_COUNT

    private fun binOf(pct: Int) = (pct.coerceIn(0, 100) / BIN_PCT).coerceAtMost(BINS - 1)
}

/** Least-squares fit of a [TankCurve] from [TankObs]. */
object TankFit {
    /**
     * Null without a finite positive tank volume; with no usable observation (|Δ%| ≥ 5, finite positive litres
     * and weight) — the linear curve.
     */
    fun fit(obs: List<TankObs>, tankL: Double): TankCurve? {
        if (!tankL.isFinite() || tankL <= 0.0) return null
        val prior = tankL / BINS
        val rows = obs.filter { usable(it) }.map { coverage(it) to it }
        if (rows.isEmpty()) return TankCurve(tankL, List(BINS) { prior }, List(BINS) { 0 }, 0.0, 0)

        // Weighted normal equations (AᵀWA) s = AᵀW b, with prior rows s_i = prior at weight 0.5.
        val m = Array(BINS) { i -> DoubleArray(BINS).also { it[i] = PRIOR_WEIGHT } }
        val rhs = DoubleArray(BINS) { PRIOR_WEIGHT * prior }
        for ((c, o) in rows) {
            for (i in 0 until BINS) {
                rhs[i] += o.weight * c[i] * o.litres
                for (j in 0 until BINS) m[i][j] += o.weight * c[i] * c[j]
            }
        }
        val raw = solve(m, rhs).map { it.coerceAtLeast(MIN_BIN_SHARE * prior) }
        val scale = tankL / raw.sum()
        val bins = raw.map { it * scale }

        var sw = 0.0
        var swr2 = 0.0
        for ((c, o) in rows) {
            val r = (0 until BINS).sumOf { c[it] * bins[it] } - o.litres
            sw += o.weight
            swr2 += o.weight * r * r
        }
        // confidence needs narrow evidence: a wide refuel shapes the fit but vouches for no single bin
        val counts = List(BINS) { i ->
            rows.count { (c, o) -> hi(o) - lo(o) <= CONFIDENT_MAX_SPAN_PCT && c[i] >= CONFIDENT_MIN_COVER }
        }
        return TankCurve(tankL, bins, counts, if (sw > 0.0) sqrt(swr2 / sw) else 0.0, rows.size)
    }

    private fun lo(o: TankObs) = minOf(o.fromPct, o.toPct).coerceIn(0, 100)
    private fun hi(o: TankObs) = maxOf(o.fromPct, o.toPct).coerceIn(0, 100)

    /** Finite positive litres and weight, and a clamped span of at least 5 %. */
    private fun usable(o: TankObs): Boolean =
        o.litres.isFinite() && o.litres > 0.0 && o.weight.isFinite() && o.weight > 0.0 &&
            hi(o) - lo(o) >= MIN_DELTA_PCT

    /** Fraction of each bin covered by [o]'s % span (clamped to 0–100). */
    private fun coverage(o: TankObs): DoubleArray {
        val lo = lo(o)
        val hi = hi(o)
        return DoubleArray(BINS) { i ->
            (minOf(hi, i * BIN_PCT + BIN_PCT) - maxOf(lo, i * BIN_PCT)).coerceAtLeast(0) / BIN_PCT.toDouble()
        }
    }

    /** Gaussian elimination with partial pivoting; [a] is positive definite here (prior rows), so non-singular. */
    private fun solve(a: Array<DoubleArray>, b: DoubleArray): List<Double> {
        val n = b.size
        for (col in 0 until n) {
            val piv = (col until n).maxByOrNull { abs(a[it][col]) }!!
            if (piv != col) {
                a[col] = a[piv].also { a[piv] = a[col] }
                b[col] = b[piv].also { b[piv] = b[col] }
            }
            for (r in col + 1 until n) {
                val f = a[r][col] / a[col][col]
                for (k in col until n) a[r][k] -= f * a[col][k]
                b[r] -= f * b[col]
            }
        }
        val x = DoubleArray(n)
        for (r in n - 1 downTo 0) {
            val acc = (r + 1 until n).sumOf { a[r][it] * x[it] }
            x[r] = (b[r] - acc) / a[r][r]
        }
        return x.toList()
    }
}
