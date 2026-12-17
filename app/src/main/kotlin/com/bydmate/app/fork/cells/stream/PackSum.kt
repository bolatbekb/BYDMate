package com.bydmate.app.fork.cells.stream

import kotlin.math.abs

/** How far the sum of the cells may be from the pack voltage, as a share of it (cell and pack reads are not simultaneous). */
private const val PACK_SUM_TOLERANCE = 0.03
private const val MV_PER_V = 1000.0

/**
 * The cells add up to the pack voltage within [PACK_SUM_TOLERANCE]: the proof of a cell count taken from the stream when
 * the car cannot declare it (over 255). No pack voltage — no proof, so no.
 */
internal fun addsUpToPack(cellsMv: IntArray, packV: Int?): Boolean {
    if (packV == null || packV <= 0) return false
    val sumV = cellsMv.sum() / MV_PER_V
    return abs(sumV - packV) <= packV * PACK_SUM_TOLERANCE
}
