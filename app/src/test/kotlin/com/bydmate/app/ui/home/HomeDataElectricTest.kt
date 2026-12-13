package com.bydmate.app.ui.home

import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.ui.dashboard.DashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The retro racks drop the tank, the fuel meters and «Hybrid» only on a car the app confirmed as electric. */
class HomeDataElectricTest {

    @Test fun onlyAConfirmedEvIsElectric() {
        assertTrue(HomeData.from(DashboardUiState(vehicleKind = VehicleKind.EV), live = null).electric)
        assertFalse(HomeData.from(DashboardUiState(vehicleKind = VehicleKind.HYBRID), live = null).electric)
        // not known yet: the racks stay as they are, so the screen does not jump on a cold start
        assertFalse(HomeData.from(DashboardUiState(vehicleKind = VehicleKind.UNKNOWN), live = null).electric)
    }

    @Test fun healthIsAWholePercent() {
        assertEquals(97, HomeData.from(DashboardUiState(currentSoh = 96.6f), live = null).sohWhole)
        assertEquals(null, HomeData.from(DashboardUiState(), live = null).sohWhole)
    }
}
