package com.bydmate.app.fork.metrics

import com.bydmate.app.ui.dashboard.DashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarNumbersTest {
    private fun mi(state: DashboardUiState) = MetricInputs(state, null, null, null, null, 0L)

    @Test fun carRangePrefersStateThenEstimate() {
        assertEquals(300, carRangeKm(mi(DashboardUiState(evRangeKm = 300))))
        assertEquals(250, carRangeKm(mi(DashboardUiState(estimatedRangeKm = 250.4)))) // rounded, no ev figure
        assertNull(carRangeKm(mi(DashboardUiState())))
    }

    @Test fun fuelRange() {
        assertEquals(400, fuelRangeKm(mi(DashboardUiState(fuelRangeKm = 400))))
        assertNull(fuelRangeKm(mi(DashboardUiState())))
    }

    @Test fun totalRangeSumsOrNull() {
        assertEquals(700, totalRangeKm(mi(DashboardUiState(evRangeKm = 300, fuelRangeKm = 400))))
        assertEquals(300, totalRangeKm(mi(DashboardUiState(evRangeKm = 300)))) // fuel null → ev + 0
        assertNull(totalRangeKm(mi(DashboardUiState())))
    }

    @Test fun plausibleTempDropsSentinels() {
        assertEquals(22, plausibleTempC(22))
        assertNull(plausibleTempC(-10011))
        assertNull(plausibleTempC(65535))
        assertNull(plausibleTempC(300))
        assertNull(plausibleTempC(null))
    }
}
