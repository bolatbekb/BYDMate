package com.bydmate.app.fork.alerts

import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.source.CoolantAlertSource
import com.bydmate.app.fork.alerts.source.Readiness
import com.bydmate.app.fork.alerts.source.ReadinessHint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoolantAlertSourceTest {

    private fun source(vararg temps: Int?) =
        CoolantAlertSource(flowOf(*temps), flowOf(true), now = { 7L })

    @Test fun `coolant 101 is a warning, 109 critical`() = runTest {
        val out = source(101, 109).alerts().toList()
        assertEquals("", out[0].single().itemKey)
        assertEquals(Severity.WARNING, out[0].single().severity)
        assertEquals(Severity.CRITICAL, out[1].single().severity)
    }

    @Test fun `back to 97 clears after the 3 degree margin`() = runTest {
        val out = source(101, 98, 96).alerts().toList()
        assertEquals(Severity.WARNING, out[1].single().severity)
        assertTrue(out[2].isEmpty())
    }

    @Test fun `unreadable temperature is silent`() = runTest {
        val out = source(101, null).alerts().toList()
        assertTrue(out[1].isEmpty())
    }

    @Test fun `not visible means unavailable and silent`() = runTest {
        val untouched: Flow<Int?> = flow { throw AssertionError("temp must not be collected") }
        val s = CoolantAlertSource(untouched, flowOf(false), now = { 7L })
        assertTrue(s.alerts().first().isEmpty())
        assertEquals(Readiness.Unavailable(ReadinessHint.NOT_THIS_CAR), s.readiness.first())
    }
}
