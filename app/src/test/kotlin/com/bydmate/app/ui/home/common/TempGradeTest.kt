package com.bydmate.app.ui.home.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TempGradeTest {
    @Test fun toneIsZeroWithinTheComfortBand() {
        assertEquals(0f, tempTone(TempKind.OUTSIDE, 18), 0f) // comfort 12..24
        assertEquals(0f, tempTone(TempKind.CABIN, 22), 0f)   // comfort 18..25
        assertEquals(0f, tempTone(TempKind.BATTERY, 25), 0f) // comfort 15..35
    }
    @Test fun toneReachesMinusOneAtColdEndPlusOneAtHotEnd() {
        assertEquals(-1f, tempTone(TempKind.OUTSIDE, -15), 0f)
        assertEquals(1f, tempTone(TempKind.OUTSIDE, 40), 0f)
        assertEquals(-1f, tempTone(TempKind.CABIN, 2), 0f)
        assertEquals(1f, tempTone(TempKind.CABIN, 36), 0f)
        assertEquals(-1f, tempTone(TempKind.BATTERY, -10), 0f)
        assertEquals(1f, tempTone(TempKind.BATTERY, 50), 0f)
    }
    @Test fun coldReadsBlueSideHotReadsRedSide() {
        assertTrue(tempTone(TempKind.OUTSIDE, 7) < 0f)  // cool outside → blue side
        assertTrue(tempTone(TempKind.BATTERY, 5) < 0f)  // cold pack → blue (a thermometer, not an alarm)
        assertTrue(tempTone(TempKind.BATTERY, 40) > 0f) // warm pack → red side
        assertEquals(-1f, tempTone(TempKind.BATTERY, -40), 0f) // clamps past the ends
        assertEquals(1f, tempTone(TempKind.CABIN, 99), 0f)
    }
    @Test fun fractionSpansColdEndToHotEnd() {
        assertEquals(0f, tempFraction(TempKind.OUTSIDE, -15), 0f)
        assertEquals(1f, tempFraction(TempKind.OUTSIDE, 40), 0f)
        assertEquals(0f, tempFraction(TempKind.BATTERY, -50), 0f) // clamped
    }
    @Test fun colourRunsColdBlueToHotRed() {
        val cold = tempGradeColor(TempKind.BATTERY, -10)!!
        val hot = tempGradeColor(TempKind.BATTERY, 50)!!
        assertTrue("cold is bluer", cold.blue > hot.blue)
        assertTrue("hot is redder", hot.red > cold.red)
    }
    @Test fun colourIsNullForUnknown() {
        assertNull(tempGradeColor(TempKind.BATTERY, null))
    }
}
