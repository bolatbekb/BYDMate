package com.bydmate.app.ui.home.common

import org.junit.Assert.assertEquals
import org.junit.Test

class TempGradeTest {
    @Test fun fractions() {
        assertEquals(0.2875f, tempFraction(TempKind.OUTSIDE, -7), 0.0001f)
        assertEquals(1f, tempFraction(TempKind.CABIN, 99), 0f)
        assertEquals(0f, tempFraction(TempKind.BATTERY, -50), 0f)
    }
    @Test fun batteryBandsFromBladeDatasheet() {
        // <0 and >45 red, 0–10 and 35–45 amber, 10–35 green. A ~14 °C pack is fine.
        assertEquals(TempGrade.OK, tempGrade(TempKind.BATTERY, 14))
        assertEquals(TempGrade.OK, tempGrade(TempKind.BATTERY, 10))
        assertEquals(TempGrade.OK, tempGrade(TempKind.BATTERY, 35))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.BATTERY, 9))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.BATTERY, 45))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.BATTERY, -1))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.BATTERY, 46))
    }
    @Test fun cabinComfortBand() {
        assertEquals(TempGrade.OK, tempGrade(TempKind.CABIN, 22))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.CABIN, 17))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.CABIN, 30))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.CABIN, 9))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.CABIN, 31))
    }
    @Test fun outsideMildBand() {
        // Weather, not health: green only for the mild 12–28 band; cold (incl. 7 °C) → amber, sub-zero / heat → red.
        assertEquals(TempGrade.OK, tempGrade(TempKind.OUTSIDE, 20))
        assertEquals(TempGrade.OK, tempGrade(TempKind.OUTSIDE, 12))
        assertEquals(TempGrade.OK, tempGrade(TempKind.OUTSIDE, 28))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.OUTSIDE, 7))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.OUTSIDE, 36))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.OUTSIDE, -1))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.OUTSIDE, 37))
    }
    @Test fun gradeColourIsNullOnlyForUnknown() {
        assertEquals(null, tempGradeColor(TempKind.BATTERY, null))
        assertEquals(TempColors.ok, tempGradeColor(TempKind.BATTERY, 20))
        assertEquals(TempColors.alarm, tempGradeColor(TempKind.OUTSIDE, 50))
    }
}
