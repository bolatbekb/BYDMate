package com.bydmate.app.fork.hybrid

import com.bydmate.app.data.local.EnergyDataDeadDetector
import com.bydmate.app.data.local.EnergyDataReader
import com.bydmate.app.data.local.dao.LastStateDao
import com.bydmate.app.data.local.dao.TripDao
import com.bydmate.app.data.local.entity.TripEntity
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.data.remote.diParsData
import com.bydmate.app.data.trips.TripEnergySource
import com.bydmate.app.data.trips.TripRecorder
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A trip the app records itself: a hybrid pack gain (the net counter went down) is kept with its minus. */
class HybridTripRecorderGainTest {

    private val tripDao = mockk<TripDao>(relaxed = true)
    private val lastState = mockk<LastStateDao>(relaxed = true).also {
        coEvery { it.openTrip(any(), any(), any(), any(), any(), any()) } returns 1
    }
    private var clock = 0L

    private fun recorder(kind: VehicleKind) = TripRecorder(
        tripDao, lastState,
        mockk<EnergyDataReader> { every { isAvailable() } returns false },
        mockk<EnergyDataDeadDetector>(relaxed = true),
        batteryCapacityKwh = { 72.9 },
        now = { clock },
        kind = { kind },
    )

    private fun tick(powerState: Int, mileage: Double, soc: Int, elec: Double?, rpm: Int? = null): DiParsData =
        diParsData(powerState = powerState, mileage = mileage, soc = soc, totalElecConsumption = elec).copy(engineRpm = rpm)

    private suspend fun TripRecorder.at(ms: Long, data: DiParsData) {
        clock = ms
        consume(data)
    }

    /** Counter 100.0 at the start, [endElec] when parked; SOC 50 → [endSoc]. */
    private suspend fun drive(kind: VehicleKind, endElec: Double, endSoc: Int): TripEntity {
        val rec = recorder(kind)
        rec.at(0, tick(powerState = 2, mileage = 1000.0, soc = 50, elec = 100.0))
        rec.at(10_000, tick(powerState = 2, mileage = 1040.0, soc = endSoc, elec = endElec))
        rec.at(20_000, tick(powerState = 0, mileage = 1040.0, soc = endSoc, elec = null, rpm = 0))
        rec.at(80_000, tick(powerState = 0, mileage = 1040.0, soc = endSoc, elec = null, rpm = 0))
        rec.at(120_000, tick(powerState = 0, mileage = 1040.0, soc = endSoc, elec = endElec, rpm = 0))
        val trip = slot<TripEntity>()
        coVerify(exactly = 1) { tripDao.insert(capture(trip)) }
        return trip.captured
    }

    @Test fun `hybrid - a trip that put energy back keeps its negative kWh from the counter`() = runTest {
        val trip = drive(VehicleKind.HYBRID, endElec = 99.4, endSoc = 51)
        assertEquals(-0.6, trip.kwhConsumed!!, 1e-9)
        assertEquals(TripEnergySource.BMS_COUNTER, trip.energySource)
    }

    @Test fun `hybrid - a gain the SOC cannot explain is no figure`() = runTest {
        val trip = drive(VehicleKind.HYBRID, endElec = 90.0, endSoc = 51) // 10 kWh back on +1 % SOC
        assertNull(trip.kwhConsumed)
        assertNull(trip.energySource)
    }
}
