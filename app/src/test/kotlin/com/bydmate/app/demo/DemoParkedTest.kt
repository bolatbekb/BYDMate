package com.bydmate.app.demo

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoParkedTest {
    @Test fun cycleDrivesThenParks() {
        assertFalse(DemoCar.isParked(0L, forced = false))
        assertTrue(DemoCar.isParked(11 * 60_000L, forced = false))
    }

    @Test fun forcedParkedAlwaysParks() {
        assertTrue(DemoCar.isParked(0L, forced = true))
        assertTrue(DemoCar.isParked(5 * 60_000L, forced = true))
    }
}
