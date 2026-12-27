package com.bydmate.app.fork.cells.motors

import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.demo.DemoCar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorFrameChoiceTest {

    private fun temps(mF: Int?, iF: Int?, mR: Int?, iR: Int?): DiParsData =
        DemoCar.snapshot(0L).copy(motorTempFront = mF, inverterTempFront = iF, motorTempRear = mR, inverterTempRear = iR)

    /** Han L (176), log 2026-12-26: the author's rear fids live (29 / 8 °C), the front just as real on the author's 4.4.1. */
    private val hanL = temps(17, 15, 29, 8)

    /** Leopard 5: the author's fids read −40 and 182–209 there. */
    private val l5 = temps(-40, 30, 25, 200)

    @Test fun `only the Leopard 5 and 8 may use the 0x4DA frame`() {
        listOf(153, 222, 237, 304, 376, 155, 279, 313, 340, 381, 447).forEach { assertTrue("$it", isLeopardMotorFrameCar(it)) }
        listOf(176, 177, 121, 260, 265, 182).forEach { assertFalse("$it", isLeopardMotorFrameCar(it)) }
        assertFalse(isLeopardMotorFrameCar(null))
    }

    @Test fun `author values are broken when any present axle is not a temperature`() {
        assertFalse(authorMotorTempsBroken(hanL, frontAbsent = false, rearAbsent = false))
        assertTrue(authorMotorTempsBroken(l5, frontAbsent = false, rearAbsent = false))
        assertTrue(authorMotorTempsBroken(temps(20, null, 30, 30), false, false))
        // no data yet is no verdict
        assertFalse(authorMotorTempsBroken(null, false, false))
        // an absent axle (#426) does not count: a single-motor car with real rear values works
        assertFalse(authorMotorTempsBroken(temps(-40, 200, 40, 35), frontAbsent = true, rearAbsent = false))
    }

    @Test fun `Han L keeps the author values even when they fail - never the Leopard frame`() = runTest {
        val live = MutableStateFlow<DiParsData?>(hanL)
        val choice = MotorFrameChoice(MutableStateFlow(false), live, { false }, { false }, backgroundScope)
        testScheduler.runCurrent()
        assertFalse(choice.dm40.value)
        live.value = l5 // garbage on a non-Leopard car still never switches to 0x4DA
        testScheduler.runCurrent()
        assertFalse(choice.dm40.value)
    }

    @Test fun `a Leopard with working author values keeps them`() = runTest {
        val choice = MotorFrameChoice(MutableStateFlow(true), MutableStateFlow(hanL), { false }, { false }, backgroundScope)
        testScheduler.runCurrent()
        assertFalse(choice.dm40.value)
    }

    @Test fun `a Leopard whose author values fail switches to 0x4DA and stays there`() = runTest {
        val live = MutableStateFlow<DiParsData?>(null)
        val leopard = MutableStateFlow(false)
        val choice = MotorFrameChoice(leopard, live, { false }, { false }, backgroundScope)
        testScheduler.runCurrent()
        assertFalse(choice.dm40.value) // model not known yet, no data

        leopard.value = true
        live.value = l5
        testScheduler.runCurrent()
        assertTrue(choice.dm40.value)

        live.value = hanL // the author values come back in range: no flip back within the process
        testScheduler.runCurrent()
        assertEquals(true, choice.dm40.value)
    }
}
