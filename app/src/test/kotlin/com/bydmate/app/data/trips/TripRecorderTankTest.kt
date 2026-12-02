package com.bydmate.app.data.trips

import com.bydmate.app.data.local.EnergyDataDeadDetector
import com.bydmate.app.data.local.EnergyDataReader
import com.bydmate.app.data.local.dao.LastStateDao
import com.bydmate.app.data.local.dao.TripDao
import com.bydmate.app.data.local.entity.TripEntity
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.data.remote.diParsData
import com.bydmate.app.fork.tank.TripTankRecorder
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** fork: the tank % hook — the open tick and the same end edge tick the fuel counter uses. */
class TripRecorderTankTest {

    private val tripDao = mockk<TripDao>(relaxed = true)
    private val lastState = mockk<LastStateDao>(relaxed = true).also {
        coEvery { it.openTrip(any(), any(), any(), any(), any(), any()) } returns 1
    }
    private val tank = mockk<TripTankRecorder>(relaxed = true)
    private var clock = 0L

    private fun recorder(kind: VehicleKind) = TripRecorder(
        tripDao, lastState,
        mockk<EnergyDataReader> { every { isAvailable() } returns false },
        mockk<EnergyDataDeadDetector>(relaxed = true),
        batteryCapacityKwh = { 72.9 },
        now = { clock },
        kind = { kind },
        tripTank = tank,
    )

    private fun car(on: Boolean, km: Double, pct: Int?, fuel: Double?): DiParsData =
        diParsData(powerState = if (on) 2 else 0, mileage = km, soc = 60)
            .copy(fuelPercent = pct, fuelTotalL = fuel, mileageHevKm = 6766, engineRpm = if (on) null else 0)

    private suspend fun TripRecorder.at(ms: Long, data: DiParsData) {
        clock = ms
        consume(data)
    }

    @Test fun `hybrid - tank percent at the open tick and at the same end edge as the fuel counter`() = runTest {
        val rec = recorder(VehicleKind.HYBRID)
        rec.at(0, car(on = true, km = 1000.0, pct = 64, fuel = 858.0))
        rec.at(10_000, car(on = true, km = 1012.0, pct = 51, fuel = 864.3))
        // parked: each tick has its own counter and %, so the edge the trip used is identifiable
        val pctByFuel = mapOf(864.3 to 51, 864.4 to 50, 864.5 to 49, 864.6 to 48)
        rec.at(20_000, car(on = false, km = 1012.0, pct = 50, fuel = 864.4))
        rec.at(80_000, car(on = false, km = 1012.0, pct = 49, fuel = 864.5))
        rec.at(120_000, car(on = false, km = 1012.0, pct = 48, fuel = 864.6))

        val trip = slot<TripEntity>()
        coVerify(exactly = 1) { tripDao.insert(capture(trip)) }
        val open = slot<DiParsData>()
        val close = slot<DiParsData>()
        coVerify(exactly = 1) { tank.onOpen(0L, capture(open)) }
        coVerify(exactly = 1) { tank.onClose(0L, capture(close)) }
        assertEquals(64, open.captured.fuelPercent)
        assertEquals(858.0, open.captured.fuelTotalL!!, 1e-9)
        val endFuel = trip.captured.fuelTotalEnd!!
        assertEquals(endFuel, close.captured.fuelTotalL!!, 1e-9)
        assertEquals(pctByFuel.getValue(endFuel), close.captured.fuelPercent)
    }

    @Test fun `EV - no tank calls at either edge`() = runTest {
        val rec = recorder(VehicleKind.EV)
        rec.at(0, diParsData(powerState = 2, mileage = 1000.0, soc = 60).copy(fuelPercent = 255))
        rec.at(10_000, diParsData(powerState = 0, mileage = 1012.0, soc = 55).copy(fuelPercent = 255))

        coVerify(exactly = 1) { tripDao.insert(any()) }
        coVerify(exactly = 0) { tank.onOpen(any(), any()) }
        coVerify(exactly = 0) { tank.onClose(any(), any()) }
    }
}
