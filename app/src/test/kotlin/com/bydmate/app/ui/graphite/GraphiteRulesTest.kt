package com.bydmate.app.ui.graphite

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.bydmate.app.data.autoservice.Pm25
import com.bydmate.bricks.TankCurve
import com.bydmate.bricks.tankApproxMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class GraphiteRulesTest {
    @Test fun notes() {
        assertEquals("Гололёд", outsideNote(3))
        assertNull(outsideNote(4))
        assertNull(outsideNote(null))
        assertEquals("Авто · 22,0°", cabinNote(true, true, 22))
        assertEquals("Климат · 22,0°", cabinNote(false, true, 22))
        assertNull(cabinNote(null, false, 22))
        assertNull(cabinNote(true, false, 22))
    }
    @Test fun litres() {
        assertEquals(30, litresFromPercent(50, 60.0))
        assertNull(litresFromPercent(null, 60.0))
    }
    @Test fun litresByTheCurve() {
        val curve = TankCurve(60.0, List(10) { if (it < 5) 7.2 else 4.8 }, List(10) { if (it < 5) 3 else 1 }, 0.0)
        assertEquals(36, litresFromPercent(50, 60.0, curve))
        assertEquals(22, litresFromPercent(30, 60.0, curve)) // 21.6
        assertEquals("", tankApproxMark(30, 60.0, curve))
        assertEquals("≈", tankApproxMark(70, 60.0, curve))
        assertEquals("≈", tankApproxMark(30, 60.0, null))
        // a stale curve: the old linear number
        assertEquals(25, litresFromPercent(50, 50.0, curve))
    }
    @Test fun litresWithoutACurveAreExactlyTheOldOnes() {
        // the old formula's own rounding (e.g. 50 L at 29 %, 45 L at 70 %) is kept bit for bit
        for (t in listOf(25.0, 45.0, 50.0, 60.0, 75.0, 83.0, 85.0, 90.0)) for (p in 0..100) {
            assertEquals("$t L at $p %", (p / 100.0 * t).roundToInt(), litresFromPercent(p, t, null))
        }
    }
    /** US AQI by µg/m³ (EPA 2024): 0–9 good … 225.5+ hazardous; the sensor gives whole µg/m³. */
    @Test fun pm25GradeByConcentration() {
        val cases = listOf(
            0 to AqiGrade.GOOD, 9 to AqiGrade.GOOD, 10 to AqiGrade.MODERATE, 35 to AqiGrade.MODERATE,
            36 to AqiGrade.SENSITIVE, 55 to AqiGrade.SENSITIVE, 56 to AqiGrade.UNHEALTHY, 125 to AqiGrade.UNHEALTHY,
            126 to AqiGrade.VERY_UNHEALTHY, 225 to AqiGrade.VERY_UNHEALTHY, 226 to AqiGrade.HAZARDOUS,
            3000 to AqiGrade.HAZARDOUS,
        )
        for ((v, g) in cases) assertEquals("$v", g, AqiGrade.of(v))
        assertEquals("хорошо" to AqiGrade.GOOD, pm25Quality(5))
        assertEquals("умеренно" to AqiGrade.MODERATE, pm25Quality(20))
        assertEquals("повышено" to AqiGrade.SENSITIVE, pm25Quality(40))
        assertEquals("вредно" to AqiGrade.UNHEALTHY, pm25Quality(80))
        assertEquals("очень вредно" to AqiGrade.VERY_UNHEALTHY, pm25Quality(150))
        assertEquals("опасно" to AqiGrade.HAZARDOUS, pm25Quality(300))
    }

    @Test fun pm25SidesNeedASensorAndAValue() {
        assertNull(pm25Sides(null))
        assertNull(pm25Sides(Pm25(inside = null, outside = null, levelIn = 1, levelOut = 2)))
        assertNull(pm25Sides(Pm25(inside = 12, outside = 35, levelIn = 0, levelOut = null)))
        assertEquals(
            listOf(Pm25Side("Салон", 12, "умеренно", AqiGrade.MODERATE), Pm25Side("Снаружи", 35, "умеренно", AqiGrade.MODERATE)),
            pm25Sides(Pm25(inside = 12, outside = 35, levelIn = 1, levelOut = 2)),
        )
        // the SDK level only says the side is there; the grade comes from the µg/m³
        assertEquals(
            listOf(Pm25Side("Снаружи", 80, "вредно", AqiGrade.UNHEALTHY)),
            pm25Sides(Pm25(inside = 12, outside = 80, levelIn = null, levelOut = 1)),
        )
    }

    /** Owner 2026-12-17: a failed or empty read is «—», never an old value — on a car whose sensor has answered. */
    @Test fun aFailedReadIsADashOnlyWhereTheSensorAnswered() {
        val dash = listOf(PmSide.CABIN to null, PmSide.OUTSIDE to null)
        assertEquals(dash, pm25SideValues(null, sensorSeen = true))
        assertEquals(dash, pm25SideValues(Pm25(null, null, null, null), sensorSeen = true))
        assertNull(pm25SideValues(null, sensorSeen = false))
        // the side that answered keeps its value, the other one is «—»
        assertEquals(
            listOf(PmSide.CABIN to null, PmSide.OUTSIDE to 40),
            pm25SideValues(Pm25(inside = null, outside = 40, levelIn = 2, levelOut = 3), sensorSeen = true),
        )
        // both sides served, no values: «—» on both
        assertEquals(dash, pm25SideValues(Pm25(null, null, 1, 1), sensorSeen = true))
        assertEquals(
            listOf(Pm25Side("Салон", null, null, null), Pm25Side("Снаружи", null, null, null)),
            pm25Sides(null, GrLang.RU, sensorSeen = true),
        )
    }

    /** Each grade's colour reads on its card: dark cards (Graphite / skins) and white light-scheme cards, 4.5:1. */
    @Test fun aqiColorsReadOnTheirCards() {
        val darkCards = listOf(Color(0xFF0B0F17), Color(0xFF121316), Color(0xFF1A2333))
        val lightCards = listOf(Color(0xFFFFFFFF), Color(0xFFFAFBFC))
        for (g in AqiGrade.entries) {
            darkCards.forEach { assertTrue("$g dark", contrast(aqiColor(g, light = false), it) >= 4.5f) }
            lightCards.forEach { assertTrue("$g light", contrast(aqiColor(g, light = true), it) >= 4.5f) }
        }
        assertEquals(AqiGrade.entries.size, AqiGrade.entries.map { aqiColor(it, false) }.toSet().size)
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    @Test fun footerValues() {
        assertEquals("97 %", sohText(96.6f))
        assertEquals("13,8", voltageText(13.84))
        assertEquals("3,5 МОм", insulationText(3_500))
        assertEquals("500 кОм", insulationText(500)) // below 1 МОм: a degraded reading stays in кОм
        assertEquals("10,0 МОм", insulationText(10_000))
        assertEquals("12,5 МОм", insulationText(12_480))
    }
    @Test fun onlineNeedsLinkAndFreshData() {
        val now = 1_000_000L
        assertTrue(isOnline(connected = true, lastDataAtMs = now - 5_000, nowMs = now))
        assertFalse(isOnline(connected = false, lastDataAtMs = now - 5_000, nowMs = now))
        assertFalse(isOnline(connected = true, lastDataAtMs = 0L, nowMs = now))
        assertFalse(isOnline(connected = true, lastDataAtMs = now - 120_000, nowMs = now))
    }
}
