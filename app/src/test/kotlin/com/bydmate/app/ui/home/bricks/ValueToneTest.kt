package com.bydmate.app.ui.home.bricks

import com.bydmate.app.ui.home.common.TempKind
import com.bydmate.bricks.MetricValue.Multi
import com.bydmate.bricks.MetricValue.Num
import com.bydmate.bricks.MetricValue.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValueToneTest {
    @Test fun tempKindMapping() {
        assertEquals(TempKind.OUTSIDE, tempKindOf("climate.outside"))
        assertEquals(TempKind.CABIN, tempKindOf("climate.inside"))
        assertEquals(TempKind.BATTERY, tempKindOf("bat.temp"))
        assertEquals(TempKind.MOTOR, tempKindOf("drive.motorTempF"))
        assertEquals(TempKind.MOTOR, tempKindOf("drive.invTempR"))
        assertEquals(TempKind.COOLANT, tempKindOf("phev.coolant"))
        assertEquals(TempKind.TYRE, tempKindOf("tyre.temp"))
        assertNull(tempKindOf("bat.soc"))
    }

    @Test fun nonTemperatureOrEmptyHasNoThermometerColour() {
        assertNull(tempMetricColor("bat.soc", Num(55.0)))
        assertNull(tempMetricColor("climate.outside", null))
    }

    @Test fun coldReadsBlueHotReadsRed() {
        val cold = tempMetricColor("climate.outside", Num(-10.0))!!
        val hot = tempMetricColor("climate.outside", Num(38.0))!!
        assertTrue("cold is bluer", cold.blue > hot.blue)
        assertTrue("hot is redder", hot.red > cold.red)
    }

    @Test fun spanColoursByTheReadingFurthestFromComfort() {
        // bat.temp 20 / 30 / 46: 46 °C is furthest from the 15–35 comfort band → red side.
        val hot = tempMetricColor("bat.temp", Span(20.0, 30.0, 46.0))!!
        val comfortable = tempMetricColor("bat.temp", Num(25.0))!!
        assertTrue(hot.red > comfortable.red)
    }

    @Test fun multiColoursByTheExtreme() {
        // tyres 20 / 85 / — / 30: the 85 °C tyre dominates.
        val hot = tempMetricColor("tyre.temp", Multi(listOf(20.0, 85.0, null, 30.0)))!!
        val mild = tempMetricColor("tyre.temp", Num(25.0))!!
        assertTrue(hot.red > mild.red)
    }
}
