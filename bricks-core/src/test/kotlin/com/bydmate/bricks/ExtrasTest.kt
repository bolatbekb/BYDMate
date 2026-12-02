package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

class ExtrasTest {
    @Test fun extraNeedsPinned() {
        assertEquals(emptySet<ExtraNeed>(), extraNeeds(setOf("bat.soc", "drive.speed", "tyre.pressure")))
        assertEquals(setOf(ExtraNeed.TARIFF, ExtraNeed.CLOCK), extraNeeds(setOf("trip.cost", "trip.duration")))
        assertEquals(setOf(ExtraNeed.RANGE, ExtraNeed.CELLS, ExtraNeed.DTC, ExtraNeed.ALERTS, ExtraNeed.LAST_CHARGE, ExtraNeed.TODAY),
            extraNeeds(setOf("range.real", "bat.diagProbes", "health.errors", "health.alerts", "charge.cost", "period.todayKm")))
        assertEquals(setOf(ExtraNeed.CLOCK), extraNeeds(setOf("trip.avgSpeed")))
        assertEquals(setOf(ExtraNeed.COOLANT, ExtraNeed.FUEL_WEEK), extraNeeds(setOf("phev.coolant", "phev.fuelWeek", "phev.fuelTrip")))
        assertEquals(setOf(ExtraNeed.MOTOR_TEMPS),
            extraNeeds(setOf("drive.motorTempF", "drive.motorTempR", "drive.invTempF", "drive.invTempR", "drive.rpmFront")))
    }
}
