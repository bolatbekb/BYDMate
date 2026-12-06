package com.bydmate.app.fork.cells.motors

import com.bydmate.app.data.nativestack.HybridTechFixture
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.demo.DemoCar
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

    @Test fun `dm40 available takes the 0x4DA read and ignores the live fids`() {
        val read = MotorTemps(inverterFront = 26, motorFront = 37, inverterRear = 30, motorRear = 39)
        assertEquals(read, motorTempsFor(dm40Available = true, live = l5Live, dm40 = read))
    }

    @Test fun `dm40 available with a failed read is all dashes, never the live garbage`() {
        assertEquals(MotorTemps.NONE, motorTempsFor(dm40Available = true, live = l5Live, dm40 = null))
    }

    @Test fun `dm40 read values out of range are dashes one by one`() {
        val read = MotorTemps(inverterFront = -40, motorFront = 37, inverterRear = 65535, motorRear = 39)
        assertEquals(MotorTemps(null, 37, null, 39), motorTempsFor(dm40Available = true, live = null, dm40 = read))
    }

    @Test fun `no dm40 uses the live data`() {
        val live = DemoCar.snapshot(0L).copy(
            motorTempFront = 52, inverterTempFront = 44, motorTempRear = 61, inverterTempRear = 47,
        )
        val ignored = MotorTemps(1, 2, 3, 4)
        assertEquals(MotorTemps(44, 52, 47, 61), motorTempsFor(dm40Available = false, live = live, dm40 = ignored))
    }

    @Test fun `live minus 40 and out of range are dashes`() {
        assertEquals(MotorTemps(30, null, null, 25), motorTempsFor(dm40Available = false, live = l5Live, dm40 = null))
        assertEquals(MotorTemps.NONE, motorTempsFor(dm40Available = false, live = null, dm40 = null))
    }

    @Test fun `hybrid dump keeps the real rear motor and drops nothing else of value`() = runTest {
        val t = motorTempsFor(dm40Available = false, live = HybridTechFixture.snapshot(), dm40 = null)
        assertNull(t.inverterRear) // 202 °C in the dump
        assertEquals(12, t.motorRear)
    }

    @Test fun `an absent axle (#426) shows dashes on either source`() {
        val qin = DemoCar.snapshot(0L).copy(
            motorTempFront = 20, inverterTempFront = 30, motorTempRear = -36, inverterTempRear = 58,
        )
        assertEquals(MotorTemps(30, 20, null, null), motorTempsFor(false, qin, null, rearAbsent = true))
        assertEquals(MotorTemps(null, null, 58, -36), motorTempsFor(false, qin, null, frontAbsent = true))
        assertEquals(MotorTemps(30, 20, 58, -36), motorTempsFor(false, qin, null))
        // presence also dashes an axle on the dm40 path
        val read = MotorTemps(30, 20, 58, 36)
        assertEquals(MotorTemps(30, 20, null, null), motorTempsFor(true, null, read, rearAbsent = true))
    }

    @Test fun `source polls the reader only when dm40 is available and only while collected`() = runTest {
        var reads = 0
        val reader = object : MotorTempsReader {
            override suspend fun read(): MotorTemps? { reads++; return MotorTemps(26, 37, 30, 39) }
        }
        val dm40 = MutableStateFlow(false)
        val live = MutableStateFlow<DiParsData?>(DemoCar.snapshot(0L).copy(motorTempFront = 52))
        val source = MotorTempsSource(dm40, live, reader, { false }, { false }, backgroundScope, pollMs = 1_000L)
        assertEquals(0, reads) // nobody collects

        val seen = mutableListOf<MotorTemps>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { source.temps.collect { seen += it } }
        assertEquals(52, source.temps.first { it.motorFront != null }.motorFront)
        assertEquals(0, reads) // no reads while on the live path

        dm40.value = true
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
            flowOf(true), flowOf(null), reader, { false }, { false }, backgroundScope, pollMs = 1_000L,
        )
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { source.temps.collect { } }
        advanceTimeBy(2_500L)
        assertEquals(MotorTemps.NONE, source.temps.value)
        assertEquals(true, reads >= 2)
        job.cancel()
    }

    @Test fun `switching to dm40 shows dashes until the first reply, not the old live values`() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<MotorTemps?>()
        val reader = object : MotorTempsReader {
            override suspend fun read(): MotorTemps? = gate.await()
        }
        val dm40 = MutableStateFlow(false)
        val live = MutableStateFlow<DiParsData?>(
            DemoCar.snapshot(0L).copy(motorTempFront = 52, inverterTempFront = 44, motorTempRear = 61, inverterTempRear = 47),
        )
        val source = MotorTempsSource(dm40, live, reader, { false }, { false }, backgroundScope, pollMs = 1_000L)
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { source.temps.collect { } }
        assertEquals(MotorTemps(44, 52, 47, 61), source.temps.first { it.motorFront == 52 })

        dm40.value = true
        testScheduler.runCurrent()
        assertEquals(MotorTemps.NONE, source.temps.value) // the reader is still suspended
        gate.complete(MotorTemps(26, 37, 30, 39))
        assertEquals(MotorTemps(26, 37, 30, 39), source.temps.first { it.motorFront == 37 })
        job.cancel()
    }
}
