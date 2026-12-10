package com.bydmate.app.ui.home.graphite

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
    @Test fun pm25QualityByLevel() {
        assertEquals("отлично" to Tone.ELECTRIC, pm25Quality(1))
        assertEquals("хорошо" to Tone.ELECTRIC, pm25Quality(2))
        assertEquals("средне" to Tone.FUEL, pm25Quality(3))
        listOf(4, 5, 6).forEach { assertEquals("плохо" to Tone.HEAT, pm25Quality(it)) }
        assertNull(pm25Quality(null))
        assertNull(pm25Quality(0))
        assertNull(pm25Quality(7))
    }
    @Test fun pm25SidesNeedLevelAndValue() {
        assertNull(pm25Sides(null))
        assertNull(pm25Sides(Pm25(inside = null, outside = null, levelIn = 1, levelOut = 2)))
        assertNull(pm25Sides(Pm25(inside = 12, outside = 35, levelIn = 0, levelOut = null)))
        assertEquals(
            listOf(Pm25Side("Салон", 12, "отлично", Tone.ELECTRIC), Pm25Side("Снаружи", 35, "хорошо", Tone.ELECTRIC)),
            pm25Sides(Pm25(inside = 12, outside = 35, levelIn = 1, levelOut = 2)),
        )
        assertEquals(
            listOf(Pm25Side("Снаружи", 80, "плохо", Tone.HEAT)),
            pm25Sides(Pm25(inside = 12, outside = 80, levelIn = null, levelOut = 4)),
        )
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
