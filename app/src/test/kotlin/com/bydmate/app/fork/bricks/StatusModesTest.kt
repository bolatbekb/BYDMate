package com.bydmate.app.fork.bricks

import com.bydmate.app.data.vehicle.DriveMode
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusModesTest {
    @Test fun everydayModeGoesToTheEverydayPlace() {
        assertEquals(StatusModes(DriveMode.SPORT, null), statusModes(DriveMode.SPORT, true, true))
    }

    @Test fun terrainModeGoesToTheOffRoadPlace() {
        assertEquals(StatusModes(null, DriveMode.SNOW), statusModes(DriveMode.SNOW, true, true))
        assertEquals(StatusModes(null, DriveMode.SMART), statusModes(DriveMode.SMART, true, true))
    }

    @Test fun switchedOffPartsShowNothing() {
        assertEquals(StatusModes(null, null), statusModes(DriveMode.ECO, false, true))
        assertEquals(StatusModes(null, null), statusModes(DriveMode.MUD, true, false))
    }

    @Test fun unknownModeShowsNothing() {
        assertEquals(StatusModes(null, null), statusModes(null, true, true))
    }
}
