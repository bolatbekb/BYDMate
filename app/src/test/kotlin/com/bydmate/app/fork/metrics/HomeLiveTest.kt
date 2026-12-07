package com.bydmate.app.fork.metrics

import com.bydmate.app.demo.DemoCar
import com.bydmate.app.ui.dashboard.DashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The non-energy live readings every fork home draws, now computed once in [homeLive]. */
class HomeLiveTest {
    private fun mi(state: DashboardUiState, live: com.bydmate.app.data.remote.DiParsData?) =
        MetricInputs(state, live, null, null, null, 0L)

    @Test fun mapsLiveReadings() {
        val live = DemoCar.snapshot().copy(
            speed = 55, power = 12.5, compressorW = 1500, acStatus = 1, acCtrlMode = 0, acTemp = 21,
            gear = 4, powerState = 2, autoPark = 1, voltage12v = 12.6, insulationKohm = 9000,
            mileage = 12345.6, engineRpm = 0, insideTemp = 20, exteriorTemp = -5, avgBatTemp = 30,
        )
        val h = homeLive(mi(DashboardUiState(), live))
        assertEquals(55, h.speedKmh)
        assertEquals(12.5, h.powerKw!!, 1e-9)
        assertEquals(1.5, h.compressorKw!!, 1e-9) // 1500 W / 1000
        assertTrue(h.acOn!!) // acStatus 1
        assertTrue(h.acAuto!!) // acCtrlMode 0
        assertEquals(21, h.acTemp)
        assertEquals(4, h.gear)
        assertEquals(2, h.powerState)
        assertEquals(1, h.autoPark)
        assertEquals(12.6, h.voltage12v!!, 1e-9)
        assertEquals(9000, h.insulationKohm)
        assertEquals(12346, h.odometerKm) // 12345.6 rounded, no state odometer
        assertEquals(0, h.engineRpm)
        assertEquals(20, h.insideTemp)
        assertEquals(-5, h.outsideTemp)
        assertEquals(30, h.batteryTemp)
    }

    @Test fun stateWinsForTempsOdometerRpm() {
        val live = DemoCar.snapshot().copy(
            insideTemp = 99, exteriorTemp = 99, avgBatTemp = 99, mileage = 1.0, engineRpm = 1,
        )
        val state = DashboardUiState(
            insideTemp = 22, exteriorTemp = -5, avgBatTemp = 30, odometer = 1000.0, engineRpm = 2500,
        )
        val h = homeLive(mi(state, live))
        assertEquals(22, h.insideTemp)
        assertEquals(-5, h.outsideTemp)
        assertEquals(30, h.batteryTemp)
        assertEquals(1000, h.odometerKm)
        assertEquals(2500, h.engineRpm)
    }

    @Test fun sentinelTempsDropped() {
        val h = homeLive(mi(DashboardUiState(insideTemp = -10011, exteriorTemp = 65535, avgBatTemp = 300), null))
        assertNull(h.insideTemp)
        assertNull(h.outsideTemp)
        assertNull(h.batteryTemp)
    }

    @Test fun acFlagsReflectModes() {
        val off = homeLive(mi(DashboardUiState(), DemoCar.snapshot().copy(acStatus = 0, acCtrlMode = 1)))
        assertFalse(off.acOn!!)
        assertFalse(off.acAuto!!)
    }

    @Test fun silentCarIsAllNull() {
        val h = homeLive(mi(DashboardUiState(), null))
        assertNull(h.speedKmh)
        assertNull(h.powerKw)
        assertNull(h.odometerKm)
        assertNull(h.gear)
        assertNull(h.voltage12v)
    }
}
