package com.bydmate.app.fork.range

import java.util.Locale
import kotlin.math.roundToInt

/** Number texts of the «Прогноз запаса хода» table. Pure, fork-owned. */
object RangeTableText {
    const val UNKNOWN = "—"
    private const val MINUS = "−"
    private const val PER_100 = 100.0

    /** A plain whole number or «—». */
    fun plain(v: Int?): String = v?.toString() ?: UNKNOWN

    /** A signed difference: «+182», «−42», «0»; unknown → «—». */
    fun signed(v: Int?): String = when {
        v == null -> UNKNOWN
        v > 0 -> "+$v"
        v < 0 -> "$MINUS${-v}"
        else -> "0"
    }

    /** A per-km consumption as per 100 km, one decimal in [locale] («38,5»); unknown/implausible → null. */
    fun per100(perKm: Double?, locale: Locale): String? =
        perKm?.takeIf { it.isFinite() && it > 0.0 }?.let { String.format(locale, "%.1f", it * PER_100) }

    /** History km, whole. */
    fun km(v: Double): String = (if (v.isFinite()) v.coerceAtLeast(0.0) else 0.0).roundToInt().toString()
}
