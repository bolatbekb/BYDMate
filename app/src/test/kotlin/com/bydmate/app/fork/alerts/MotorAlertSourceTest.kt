package com.bydmate.app.fork.alerts

import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.source.MotorAlertSource
import com.bydmate.app.fork.alerts.source.Readiness
import com.bydmate.app.fork.alerts.source.ReadinessHint
import com.bydmate.app.fork.cells.motors.MotorTemps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorAlertSourceTest {

    private fun source(available: Boolean, vararg frames: MotorTemps) =
        MotorAlertSource(flowOf(*frames), flowOf(available), now = { 7L })

    private fun temps(motorF: Int? = null, invR: Int? = null) = MotorTemps(null, motorF, invR, null)

    @Test fun `front motor at 125 is a warning, at 141 critical`() = runTest {
        val out = source(available = true, temps(motorF = 125), temps(motorF = 141)).alerts().toList()
        assertEquals("motorF", out[0].single().itemKey)
        assertEquals(Severity.WARNING, out[0].single().severity)
        assertEquals(Severity.CRITICAL, out[1].single().severity)
    }

    @Test fun `inverter at 90 is a warning`() = runTest {
        val out = source(available = true, temps(invR = 90)).alerts().toList()
        assertEquals("invR", out[0].single().itemKey)
        assertEquals(Severity.WARNING, out[0].single().severity)
    }

    @Test fun `null reading clears the item`() = runTest {
        val out = source(available = true, temps(motorF = 125), temps(motorF = null)).alerts().toList()
        assertEquals(1, out[0].size)
        assertTrue(out[1].isEmpty())
    }

    @Test fun `when unavailable the source is silent and reports unavailable`() = runTest {
        val untouched: Flow<MotorTemps> = flow { throw AssertionError("temps must not be collected") }
        val s = MotorAlertSource(untouched, flowOf(false), now = { 7L })
        assertTrue(s.alerts().first().isEmpty())
        assertEquals(Readiness.Unavailable(ReadinessHint.NOT_THIS_CAR), s.readiness.first())
    }
}
