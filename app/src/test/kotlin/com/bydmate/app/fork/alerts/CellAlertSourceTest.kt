package com.bydmate.app.fork.alerts

import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.model.AlertValue
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.source.CellAlertSource
import com.bydmate.app.fork.alerts.source.Readiness
import com.bydmate.app.fork.alerts.source.ReadinessHint
import com.bydmate.app.fork.cells.data.CarProfile
import com.bydmate.app.fork.cells.data.CellsConfig
import com.bydmate.app.fork.cells.data.CheckView
import com.bydmate.app.fork.cells.verdict.Evaluation
import com.bydmate.app.fork.cells.verdict.Level
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CellAlertSourceTest {
    private val on = CellsConfig(CarProfile.LEOPARD5_318, true, 60, CheckView.entries.first())

    private fun eval(level: Level) = mockk<Evaluation> { every { this@mockk.level } returns level }

    private fun source(vararg levels: Level?, config: CellsConfig = on, clock: () -> Long = { 7L }) =
        CellAlertSource(flowOf(*levels.map { l -> l?.let(::eval) }.toTypedArray()), flowOf(config), clock)

    @Test fun `watch verdict is a warning`() = runTest {
        val a = source(Level.WATCH).alerts().toList().last().single()
        assertEquals(AlertSourceId.CELL_IMBALANCE, a.sourceId)
        assertEquals("", a.itemKey)
        assertEquals(Severity.WARNING, a.severity)
        assertEquals(AlertValue.Verdict(Level.WATCH), a.value)
    }

    @Test fun `service verdict is critical`() = runTest {
        assertEquals(Severity.CRITICAL, source(Level.SERVICE).alerts().toList().last().single().severity)
    }

    @Test fun `ok verdict is no alert`() = runTest {
        assertTrue(source(Level.OK).alerts().toList().last().isEmpty())
        assertTrue(source(Level.NONE).alerts().toList().last().isEmpty())
        assertTrue(source(null).alerts().toList().last().isEmpty())
    }

    @Test fun `collection off needs setup, on works regardless of the model`() = runTest {
        val off = source(Level.SERVICE, config = on.copy(collect = false))
        assertTrue(off.alerts().toList().last().isEmpty())
        assertEquals(Readiness.NeedsSetup(ReadinessHint.ENABLE_CELL_COLLECTION), off.readiness.first())
        // The model no longer gates the source: collection on with no chosen model still works.
        assertEquals(Readiness.Working, source(Level.OK, config = on.copy(profile = CarProfile.NONE)).readiness.first())
        assertEquals(Readiness.Working, source(Level.OK).readiness.first())
    }

    @Test fun `firstSeen stays while the level stays`() = runTest {
        var t = 0L
        val out = source(Level.WATCH, Level.WATCH, Level.SERVICE, clock = { ++t }).alerts().toList().filter { it.isNotEmpty() }
        assertEquals(out.first().single().firstSeenMs, out[1].single().firstSeenMs)
    }
}
