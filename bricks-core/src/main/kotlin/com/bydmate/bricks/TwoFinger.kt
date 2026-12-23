package com.bydmate.bricks

import kotlin.math.abs
import kotlin.math.hypot

/** What two fingers on an app tile do (owner 2026-12-24): turn the page, zoom the app, or not known yet. */
enum class TwoFingerGesture { UNDECIDED, PAGE_NEXT, PAGE_PREV, PINCH }

/**
 * Two fingers on an app tile: one finger is the app's, two are the panel's — a swipe left or right turns the page —
 * except a pinch or a turn, which stays the app's. [d1x]..[d2y] — how far each finger moved since both were down;
 * [spread] — how much the distance between them changed. Nothing is decided until a finger has moved past [slop].
 */
object TwoFinger {
    /** A pinch: the distance between the fingers changed by more than this share of the larger finger move. */
    private const val PINCH_SHARE = 0.6f

    @Suppress("LongParameterList") // two fingers' moves, their spread and the slop: one decision
    fun classify(d1x: Float, d1y: Float, d2x: Float, d2y: Float, spread: Float, slop: Float): TwoFingerGesture {
        val m1 = hypot(d1x, d1y)
        val m2 = hypot(d2x, d2y)
        val most = maxOf(m1, m2)
        if (most < slop) return TwoFingerGesture.UNDECIDED
        if (abs(spread) > most * PINCH_SHARE) return TwoFingerGesture.PINCH
        // a page turn: both fingers the same way, mostly sideways, each past the slop
        val together = d1x * d2x > 0 && minOf(m1, m2) >= slop
        val sideways = abs(d1x + d2x) > abs(d1y + d2y)
        return when {
            together && sideways -> if (d1x + d2x < 0) TwoFingerGesture.PAGE_NEXT else TwoFingerGesture.PAGE_PREV
            m1 >= slop && m2 >= slop -> TwoFingerGesture.PINCH // apart, turning, or up/down: the app's
            else -> TwoFingerGesture.UNDECIDED
        }
    }
}
