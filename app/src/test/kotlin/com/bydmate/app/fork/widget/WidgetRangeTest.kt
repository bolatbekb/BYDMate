package com.bydmate.app.fork.widget

import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.fork.range.RealRange
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetRangeTest {
    private val fc = RealRange(evKm = 62, fuelKm = 540, totalKm = 602)

    @Test fun `the car's numbers by default`() {
        assertEquals(97.0 to 600, widgetRangeShown(WidgetRangeSource.CAR, VehicleKind.HYBRID, 97.0, 600, fc))
    }

    @Test fun `a PHEV shows the forecast's battery and fuel parts`() {
        assertEquals(62.0 to 540, widgetRangeShown(WidgetRangeSource.BYDMATE, VehicleKind.HYBRID, 97.0, 600, fc))
    }

    @Test fun `an EV shows the forecast's total`() {
        assertEquals(602.0 to null, widgetRangeShown(WidgetRangeSource.BYDMATE, VehicleKind.EV, 650.0, null, fc))
    }

    @Test fun `no forecast yet or a missing part keeps the car's number`() {
        assertEquals(97.0 to 600, widgetRangeShown(WidgetRangeSource.BYDMATE, VehicleKind.HYBRID, 97.0, 600, null))
        val noFuel = RealRange(evKm = 62, fuelKm = null, totalKm = 62)
        assertEquals(62.0 to 600, widgetRangeShown(WidgetRangeSource.BYDMATE, VehicleKind.HYBRID, 97.0, 600, noFuel))
    }

    @Test fun `a PHEV widget shows the total of both parts`() {
        assertEquals("~637", widgetPhevTotalText(97.0, 540))
        assertEquals("~540", widgetPhevTotalText(null, 540))
        assertEquals("~97", widgetPhevTotalText(96.6, null))
        assertEquals("~—", widgetPhevTotalText(null, null))
        // a big tank: the total runs into four digits (owner, 2026-12-19)
        assertEquals("~1235", widgetPhevTotalText(185.4, 1050))
        assertEquals("~1000", widgetPhevTotalText(0.0, 1000))
        assertEquals("1050", widgetKmText(1050.0))
        assertEquals("97", widgetKmText(96.6))
        assertEquals("—", widgetKmText(null))
    }
}
