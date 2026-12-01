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
    }
}
