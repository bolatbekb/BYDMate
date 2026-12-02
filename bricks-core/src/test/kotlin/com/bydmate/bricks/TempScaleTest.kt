package com.bydmate.bricks

import com.bydmate.bricks.MetricValue.Flag
import com.bydmate.bricks.MetricValue.Multi
import com.bydmate.bricks.MetricValue.Num
import com.bydmate.bricks.MetricValue.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TempScaleTest {
    @Test fun outsideBounds() {
        assertEquals(TempLevel.COLD, TempScale.level("climate.outside", Num(-0.1)))
        assertEquals(TempLevel.NORMAL, TempScale.level("climate.outside", Num(0.0)))
        assertEquals(TempLevel.NORMAL, TempScale.level("climate.outside", Num(27.9)))
        assertEquals(TempLevel.WARM, TempScale.level("climate.outside", Num(28.0)))
        assertEquals(TempLevel.HOT, TempScale.level("climate.outside", Num(35.0)))
    }

    @Test fun batteryBounds() {
        assertEquals(TempLevel.COLD, TempScale.level("bat.temp", Span(9.0, 12.0, 20.0)))
        assertEquals(TempLevel.HOT, TempScale.level("bat.temp", Span(20.0, 30.0, 46.0)))
        assertEquals(TempLevel.WARM, TempScale.level("bat.temp", Span(5.0, 20.0, 40.0)))
        assertEquals(TempLevel.NORMAL, TempScale.level("bat.temp", Span(null, 20.0, null)))
        assertNull(TempScale.level("bat.temp", Span(null, null, null)))
    }

    @Test fun motorBounds() {
        assertEquals(TempLevel.WARM, TempScale.level("drive.invTempR", Num(104.9)))
        assertEquals(TempLevel.HOT, TempScale.level("drive.invTempR", Num(105.0)))
    }

    @Test fun tyresWorstWins() {
        assertEquals(TempLevel.HOT, TempScale.level("tyre.temp", Multi(listOf(20.0, null, 81.0, 3.0))))
        assertNull(TempScale.level("tyre.temp", Multi(listOf(null, null))))
    }

    @Test fun noScale() {
        assertNull(TempScale.level("climate.set", Num(40.0)))
        assertNull(TempScale.level("bat.soc", Num(5.0)))
        assertNull(TempScale.level("climate.outside", Flag(true)))
        assertNull(TempScale.level("climate.outside", null))
    }
}
