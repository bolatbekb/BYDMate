package com.bydmate.bricks

import kotlin.math.roundToLong

/** One reading of the navigator's guidance (Ruling 14): manoeuvre code, metres to it, next street, ETA, metres left. */
data class NavInfo(val active: Boolean, val code: Int, val distanceM: Int, val street: String, val etaSec: Int, val remainM: Int)

/** The arrow a manoeuvre is drawn with: twelve kinds, the right turns (and the right U-turn) mirror the left ones. */
enum class NavTurn {
    STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, HARD_LEFT, HARD_RIGHT, UTURN, UTURN_RIGHT, ROUNDABOUT, ARRIVE, OTHER,
}

private const val ROUNDABOUT_FIRST = 24
private const val ROUNDABOUT_LAST = 34

/**
 * The arrow of a manoeuvre code as the app's guidance carries it (the map-data turn codes): 0 is no manoeuvre (null),
 * a code this table does not know is [NavTurn.OTHER].
 */
@Suppress("MagicNumber", "CyclomaticComplexMethod") // the code table itself
fun navTurn(code: Int): NavTurn? = when (code) {
    0 -> null
    1 -> NavTurn.LEFT
    2 -> NavTurn.RIGHT
    3 -> NavTurn.SLIGHT_LEFT
    4 -> NavTurn.SLIGHT_RIGHT
    7 -> NavTurn.HARD_LEFT
    8 -> NavTurn.HARD_RIGHT
    9 -> NavTurn.UTURN
    10 -> NavTurn.UTURN_RIGHT
    11 -> NavTurn.STRAIGHT
    13, in ROUNDABOUT_FIRST..ROUNDABOUT_LAST -> NavTurn.ROUNDABOUT
    48 -> NavTurn.ARRIVE
    else -> NavTurn.OTHER
}

/** A distance to show: [amount] in metres or, when [km], kilometres, with [decimals] decimals. */
data class NavDistance(val amount: Double, val km: Boolean, val decimals: Int)

private const val STEP_M = 10.0
private const val KM = 1000.0
private const val TEN_KM = 10_000.0

/** [m] rounded to 10 m: under 1 km in whole metres, under 10 km in km with one decimal, else whole km; none for m ≤ 0. */
fun navDistance(m: Int): NavDistance? {
    if (m <= 0) return null
    val r = (m / STEP_M).roundToLong() * STEP_M
    return when {
        r < KM -> NavDistance(r, km = false, decimals = 0)
        r < TEN_KM -> NavDistance(r / KM, km = true, decimals = 1)
        else -> NavDistance((r / KM).roundToLong().toDouble(), km = true, decimals = 0)
    }
}

/** What a size shows besides the arrow and the distance: the next street, and the arrival with the distance left. */
data class NavShow(val street: Boolean, val eta: Boolean)

fun navShow(size: BrickSize): NavShow = when (size) {
    BrickSize.C1x1, BrickSize.C1x2, BrickSize.C2x1, BrickSize.S -> NavShow(street = false, eta = false)
    BrickSize.C3x1, BrickSize.C5x1, BrickSize.C4x2, BrickSize.C3x3, BrickSize.M -> NavShow(street = true, eta = false)
    BrickSize.C3x4, BrickSize.C4x4, BrickSize.L, BrickSize.C12x6, BrickSize.C6x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C7x6, BrickSize.C8x6 -> NavShow(street = true, eta = true)
}

/** A route is under way: an active reading with a manoeuvre or a distance to it. */
fun navActive(info: NavInfo?): Boolean = info != null && info.active && (info.code != 0 || info.distanceM > 0)

private const val MS_PER_S = 1000L

/** The arrival time for an ETA of [etaSec] seconds from [nowMs]; none without an ETA. */
fun navArrivalMs(nowMs: Long, etaSec: Int): Long? = if (etaSec <= 0) null else nowMs + etaSec * MS_PER_S
