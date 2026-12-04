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
    @Test fun scales() {
        assertEquals(listOf(0, 100, 200, 300, 400, 500, 550), rangeScale(550).ticks)
        assertEquals(listOf(0, 100, 200, 300, 400, 530), rangeScale(530).ticks)
        assertEquals(listOf(0, 20, 40, 64), rangeScale(64).ticks)
        assertEquals(listOf(0), rangeScale(0).ticks)
    }
    @Test fun longRangeKeepsScaleReadable() {
        assertEquals(listOf(0, 200, 400, 600, 800, 1000, 1200), rangeScale(1200).ticks)
        assertEquals(listOf(0, 200, 400, 600, 700), rangeScale(700).ticks)
        assertEquals(listOf(0, 500, 1000, 1500, 2100), rangeScale(2100).ticks)
    }
    @Test fun temps() {
        assertEquals(0.2875f, tempFraction(TempKind.OUTSIDE, -7), 0.0001f)
        assertEquals(1f, tempFraction(TempKind.CABIN, 99), 0f)
        assertEquals(0f, tempFraction(TempKind.BATTERY, -50), 0f)
    }
    @Test fun tempGrades() {
        // BYD Blade (LFP): sub-zero / hot = red, cool / warm = amber, optimum = green. A ~14 °C pack is fine.
        assertEquals(TempGrade.OK, tempGrade(TempKind.BATTERY, 14))
        assertEquals(TempGrade.OK, tempGrade(TempKind.BATTERY, 10))
        assertEquals(TempGrade.OK, tempGrade(TempKind.BATTERY, 35))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.BATTERY, 9))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.BATTERY, 45))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.BATTERY, -1))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.BATTERY, 46))
        // Cabin comfort band 18–26.
        assertEquals(TempGrade.OK, tempGrade(TempKind.CABIN, 22))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.CABIN, 17))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.CABIN, 30))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.CABIN, 9))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.CABIN, 31))
        // Outside mild band 5–30.
        assertEquals(TempGrade.OK, tempGrade(TempKind.OUTSIDE, 20))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.OUTSIDE, 4))
        assertEquals(TempGrade.WARN, tempGrade(TempKind.OUTSIDE, 38))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.OUTSIDE, -11))
        assertEquals(TempGrade.ALARM, tempGrade(TempKind.OUTSIDE, 39))
    }
    @Test fun notes() {
        assertEquals("Гололёд", outsideNote(3))
        assertNull(outsideNote(4))
        assertNull(outsideNote(null))
        assertEquals("Авто · 22,0°", cabinNote(true, true, 22))
        assertEquals("Климат · 22,0°", cabinNote(false, true, 22))
        assertNull(cabinNote(null, false, 22))
        assertNull(cabinNote(true, false, 22))
    }
    @Test fun chips() {
        assertEquals("Включен · Ready", powerChip(2))
        assertEquals("Включен", powerChip(1))
        assertEquals("Выключен", powerChip(0))
        assertNull(powerChip(null))
        assertNull(engineChip(0))
        assertEquals("Двигатель заведён", engineChip(1240))
        assertEquals("HEV · ECO", modeChip("HEV", "ECO"))
        assertEquals("EV · NORMAL", modeChip("EV", "NORMAL"))
        assertEquals("EV · SPORT", modeChip("EV", "SPORT"))
        assertEquals("HEV · SNOW", modeChip("HEV", "SNOW"))
        assertEquals("EV", modeChip("EV", null))
        assertEquals("HEV", modeChip("HEV", null))
        assertNull(modeChip(null, "ECO"))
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

    /** Left edges and widths of the scale labels as RangeScaleRow lays them out (19 px, 737 wide). */
    private fun layoutOf(total: Int, w: Float = 737f): Pair<List<Int>, Pair<List<Float>, List<Float>>> {
        val ticks = rangeScale(total).ticks
        val widths = ticks.map { it.toString().length * 12.3f + if (it >= 1000) 3.5f else 0f }
        val lefts = ticks.indices.map { i ->
            when (i) {
                0 -> 0f
                ticks.lastIndex -> w - widths[i]
                else -> (ticks[i].toFloat() / total * w - widths[i] / 2f).coerceIn(0f, w - widths[i])
            }
        }
        return ticks to (lefts to widths)
    }

    private fun shown(total: Int): List<Int> {
        val (ticks, lw) = layoutOf(total)
        return visibleTicks(lw.first, lw.second, 16f).map { ticks[it] }
    }

    @Test fun normalScaleKeepsEveryLabel() {
        assertEquals(rangeScale(637).ticks, shown(637))
    }

    @Test fun nearTotalLabelIsDropped() {
        for (total in listOf(1100, 1110, 1124, 650)) {
            val s = shown(total)
            assertEquals(0, s.first()); assertEquals(total, s.last())
        }
        assertFalse(1000 in shown(1100))
        assertFalse(1200 in shown(1300))
        assertFalse(1200 in shown(1349))
        assertFalse(600 in shown(650))
    }

    @Test fun keptLabelsNeverTouch() {
        for (total in 100..2500 step 7) {
            val (_, lw) = layoutOf(total)
            val keep = visibleTicks(lw.first, lw.second, 16f)
            keep.zipWithNext().forEach { (a, b) ->
                assertTrue("total $total", lw.first[b] - (lw.first[a] + lw.second[a]) >= 16f)
            }
        }
    }
}
