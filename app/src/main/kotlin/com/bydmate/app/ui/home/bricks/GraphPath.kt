@file:Suppress("MatchingDeclarationName") // GPoint is the small point type of the graph path

package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.HistoryPoint

/** A point of a graph in drawing coordinates (y grows down). */
data class GPoint(val x: Float, val y: Float)

/**
 * [points] of the last [minutes] up to [nowMs] laid out on a [w] x [h] area: `nowMs - minutes` at x = 0,
 * `nowMs` at x = w; the window's lowest value at the bottom, its highest at the top (a flat line sits in
 * the middle). A null value is a gap: it ends one segment, the next value starts another.
 */
fun graphSegments(points: List<HistoryPoint>, nowMs: Long, minutes: Int, w: Float, h: Float): List<List<GPoint>> {
    val values = points.mapNotNull { it.v }
    if (values.isEmpty()) return emptyList()
    val lo = values.min()
    val hi = values.max()
    val from = nowMs - minutes * 60_000L
    val spanMs = (nowMs - from).coerceAtLeast(1L).toFloat()
    fun y(v: Double): Float = if (hi == lo) h / 2f else ((hi - v) / (hi - lo)).toFloat() * h
    val out = mutableListOf<List<GPoint>>()
    var cur = mutableListOf<GPoint>()
    for (p in points) {
        val v = p.v
        if (v == null) {
            if (cur.isNotEmpty()) out += cur
            cur = mutableListOf()
        } else {
            cur += GPoint((p.tMs - from) / spanMs * w, y(v))
        }
    }
    if (cur.isNotEmpty()) out += cur
    return out
}

/** Lowest and highest non-null value of [points]; null when there is none. */
internal fun windowRange(points: List<HistoryPoint>): Pair<Double, Double>? {
    val values = points.mapNotNull { it.v }
    if (values.isEmpty()) return null
    return values.min() to values.max()
}

/**
 * A value's text split into the number and what follows it («12.5 кВт» → «12.5», « кВт»), so the unit
 * can be drawn smaller. Text that does not start with a number (a state, a dash) is all number.
 */
internal fun splitValue(text: String): Pair<String, String> {
    if (!startsWithNumber(text)) {
        return text to ""
    }
    val end = text.indexOfFirst { !(it.isDigit() || it in NUMBER_CHARS) }.let { if (it < 0) text.length else it }
    return text.substring(0, end) to text.substring(end)
}

private fun startsWithNumber(text: String): Boolean {
    val first = text.firstOrNull() ?: return false
    return first.isDigit() || (first in "-−≈" && text.getOrNull(1)?.isDigit() == true)
}

private const val NUMBER_CHARS = "-−.,…≈"
