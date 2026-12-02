package com.bydmate.app.fork.cells.motors

import com.bydmate.app.data.nativestack.HybridTechFixture
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.demo.DemoCar
import com.bydmate.app.fork.cells.data.CarProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MotorTempsSourceTest {

    /** The author's fids as they read on the Leopard 5: −40 and 182–209 (here already past FieldGuards or not). */
    private val l5Live: DiParsData = DemoCar.snapshot(0L).copy(
        motorTempFront = -40, inverterTempFront = 30, motorTempRear = 25, inverterTempRear = 200,
    )

    @Test fun `leopard 5 takes the 0x4DA read and ignores the live fids`() {
        val read = MotorTemps(inverterFront = 26, motorFront = 37, inverterRear = 30, motorRear = 39)
        assertEquals(read, motorTempsFor(CarProfile.LEOPARD5_318, l5Live, read))
    }

    @Test fun `leopard 5 with a failed read is all dashes, never the live garbage`() {
        assertEquals(MotorTemps.NONE, motorTempsFor(CarProfile.LEOPARD5_318, l5Live, null))
    }

    @Test fun `leopard 5 read values out of range are dashes one by one`() {
        val read = MotorTemps(inverterFront = -40, motorFront = 37, inverterRear = 65535, motorRear = 39)
        assertEquals(MotorTemps(null, 37, null, 39), motorTempsFor(CarProfile.LEOPARD5_318, null, read))
    }

    @Test fun `no profile uses the live data`() {
        val live = DemoCar.snapshot(0L).copy(
            motorTempFront = 52, inverterTempFront = 44, motorTempRear = 61, inverterTempRear = 47,
        )
        val ignored = MotorTemps(1, 2, 3, 4)
        assertEquals(MotorTemps(44, 52, 47, 61), motorTempsFor(CarProfile.NONE, live, ignored))
    }

    @Test fun `live minus 40 and out of range are dashes`() {
        assertEquals(MotorTemps(30, null, null, 25), motorTempsFor(CarProfile.NONE, l5Live, null))
        assertEquals(MotorTemps.NONE, motorTempsFor(CarProfile.NONE, null, null))
    }

    @Test fun `hybrid dump keeps the real rear motor and drops nothing else of value`() = runTest {
        val t = motorTempsFor(CarProfile.NONE, HybridTechFixture.snapshot(), null)
        assertNull(t.inverterRear) // 202 °C in the dump
        assertEquals(12, t.motorRear)
    }

    @Test fun `an absent axle (#426) shows dashes on the live path`() {
        val qin = DemoCar.snapshot(0L).copy(
            motorTempFront = 20, inverterTempFront = 30, motorTempRear = -36, inverterTempRear = 58,
        )
        assertEquals(MotorTemps(30, 20, null, null), motorTempsFor(CarProfile.NONE, qin, null, rearAbsent = true))
        assertEquals(MotorTemps(null, null, 58, -36), motorTempsFor(CarProfile.NONE, qin, null, frontAbsent = true))
        assertEquals(MotorTemps(30, 20, 58, -36), motorTempsFor(CarProfile.NONE, qin, null))
    }

    @Test fun `source polls the reader only for the leopard 5 and only while collected`() = runTest {
        var reads = 0
        val reader = object : MotorTempsReader {
            override suspend fun read(): MotorTemps? { reads++; return MotorTemps(26, 37, 30, 39) }
        }
        val profile = MutableStateFlow(CarProfile.NONE)
        val live = MutableStateFlow<DiParsData?>(DemoCar.snapshot(0L).copy(motorTempFront = 52))
        val source = MotorTempsSource(profile, live, reader, { false }, { false }, backgroundScope, pollMs = 1_000L)
        assertEquals(0, reads) // nobody collects

        val seen = mutableListOf<MotorTemps>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { source.temps.collect { seen += it } }
        assertEquals(52, source.temps.first { it.motorFront != null }.motorFront)
        assertEquals(0, reads) // no reads for a car without its own fids

        profile.value = CarProfile.LEOPARD5_318
        assertEquals(MotorTemps(26, 37, 30, 39), source.temps.first { it.motorFront == 37 })
        advanceTimeBy(3_500L)
        val polled = reads
        assertEquals(true, polled in 3..5)

        job.cancel()
        advanceTimeBy(60_000L)
        assertEquals(true, reads <= polled + 6) // stops within the stop timeout, not forever
        val after = reads
        advanceTimeBy(60_000L)
        assertEquals(after, reads)
    }

    @Test fun `a throwing reader is dashes, not a crash, and polling goes on`() = runTest {
        var reads = 0
        val reader = object : MotorTempsReader {
            override suspend fun read(): MotorTemps? { reads++; error("helper down") }
        }
        val source = MotorTempsSource(
            flowOf(CarProfile.LEOPARD5_318), flowOf(null), reader, { false }, { false }, backgroundScope, pollMs = 1_000L,
        )
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { source.temps.collect { } }
        advanceTimeBy(2_500L)
        assertEquals(MotorTemps.NONE, source.temps.value)
        assertEquals(true, reads >= 2)
        job.cancel()
    }

    @Test fun `switching to the leopard 5 shows dashes until the first reply, not the old live values`() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<MotorTemps?>()
        val reader = object : MotorTempsReader {
            override suspend fun read(): MotorTemps? = gate.await()
        }
        val profile = MutableStateFlow(CarProfile.NONE)
        val live = MutableStateFlow<DiParsData?>(
            DemoCar.snapshot(0L).copy(motorTempFront = 52, inverterTempFront = 44, motorTempRear = 61, inverterTempRear = 47),
        )
        val source = MotorTempsSource(profile, live, reader, { false }, { false }, backgroundScope, pollMs = 1_000L)
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { source.temps.collect { } }
        assertEquals(MotorTemps(44, 52, 47, 61), source.temps.first { it.motorFront == 52 })

        profile.value = CarProfile.LEOPARD5_318
        testScheduler.runCurrent()
        assertEquals(MotorTemps.NONE, source.temps.value) // the reader is still suspended
        gate.complete(MotorTemps(26, 37, 30, 39))
        assertEquals(MotorTemps(26, 37, 30, 39), source.temps.first { it.motorFront == 37 })
        job.cancel()
    }
}
