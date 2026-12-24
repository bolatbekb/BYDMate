package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

class TwoFingerTest {
    private val slop = 10f

    @Test fun nothingBeforeTheSlop() =
        assertEquals(TwoFingerGesture.UNDECIDED, TwoFinger.classify(3f, 2f, 4f, 1f, 0f, slop))

    @Test fun bothLeftTurnsToTheNextPage() =
        assertEquals(TwoFingerGesture.PAGE_NEXT, TwoFinger.classify(-40f, 3f, -38f, -2f, 2f, slop))

    @Test fun bothRightTurnsBack() =
        assertEquals(TwoFingerGesture.PAGE_PREV, TwoFinger.classify(40f, 5f, 42f, 0f, -1f, slop))

    @Test fun apartIsAPinch() =
        assertEquals(TwoFingerGesture.PINCH, TwoFinger.classify(-30f, 0f, 30f, 0f, 60f, slop))

    @Test fun togetherSidewaysButSpreadingIsAPinch() =
        assertEquals(TwoFingerGesture.PINCH, TwoFinger.classify(10f, 0f, 50f, 0f, 40f, slop))

    @Test fun bothUpIsTheApps() =
        assertEquals(TwoFingerGesture.PINCH, TwoFinger.classify(2f, -40f, -1f, -42f, 1f, slop))

    @Test fun oneFingerMovingWaits() =
        assertEquals(TwoFingerGesture.UNDECIDED, TwoFinger.classify(-30f, 0f, -4f, 0f, 5f, slop))
}
