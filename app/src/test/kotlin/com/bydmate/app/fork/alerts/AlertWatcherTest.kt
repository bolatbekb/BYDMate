package com.bydmate.app.fork.alerts

import com.bydmate.app.fork.alerts.center.AlertsConfig
import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.model.AlertValue
import com.bydmate.app.fork.alerts.model.ScalarUnit
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.watch.PopupBatch
import com.bydmate.app.fork.alerts.watch.superviseWatch
import com.bydmate.app.fork.alerts.watch.watchAlerts
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertWatcherTest {

    private val crit = Alert(AlertSourceId.VOLT_12V, "", Severity.CRITICAL, 0L, AlertValue.Scalar(1.0, ScalarUnit.VOLT))

    @Test fun `a throwing active flow fails the watch and the supervisor's retry pops`() = runTest {
        var subscriptions = 0
        val active = flow<List<Alert>> {
            subscriptions++
            if (subscriptions == 1) error("boom")
            emit(listOf(crit))
            awaitCancellation()
        }
        val config = MutableStateFlow(AlertsConfig(emptyMap(), storageWarnPercent = 10, background = true))
        val shown = mutableListOf<PopupBatch>()
        val job = backgroundScope.launch {
            superviseWatch(now = { testScheduler.currentTime }) { watchAlerts(active, config) { shown += it; true } }
        }
        testScheduler.advanceTimeBy(4_000L)
        testScheduler.runCurrent()
        assertTrue(shown.isEmpty())
        testScheduler.advanceTimeBy(2_000L)
        testScheduler.runCurrent()
        assertTrue(job.isActive)
        assertEquals(2, subscriptions)
        assertEquals(listOf(crit), shown.map { it.top })
    }

    @Test fun `an Error in the watch also goes through the backoff`() = runTest {
        var runs = 0
        backgroundScope.launch {
            superviseWatch(now = { testScheduler.currentTime }) {
                runs++
                if (runs == 1) throw AssertionError("an Error, not an Exception")
                awaitCancellation()
            }
        }
        testScheduler.advanceTimeBy(6_000L)
        testScheduler.runCurrent()
        assertEquals(2, runs)
    }

    @Test fun `a throwing popup does not end the watch`() = runTest {
        val active = MutableStateFlow(listOf(crit))
        val config = MutableStateFlow(AlertsConfig(emptyMap(), storageWarnPercent = 10, background = true))
        var calls = 0
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            watchAlerts(active, config) { calls++; error("no window") }
        }
        active.value = listOf(crit, crit.copy(itemKey = "x", severity = Severity.WARNING))
        config.value = config.value.copy(popupLevel = Severity.WARNING)
        assertTrue(job.isActive)
        assertEquals(2, calls)
    }

    @Test fun `watcher restarts after a failure`() = runTest {
        val startedAt = mutableListOf<Long>()
        val job = backgroundScope.launch {
            superviseWatch(now = { testScheduler.currentTime }) {
                startedAt += testScheduler.currentTime
                if (startedAt.size <= 3) error("boom")
                awaitCancellation()
            }
        }
        testScheduler.advanceTimeBy(400_000L)
        testScheduler.runCurrent()
        // 5 s, then 30 s, then 5 min backoff; the fourth run stays up
        assertEquals(listOf(0L, 5_000L, 35_000L, 335_000L), startedAt)
        assertTrue(job.isActive)
        job.cancel()
    }

    @Test fun `a run that was healthy for ten minutes resets the backoff`() = runTest {
        val startedAt = mutableListOf<Long>()
        backgroundScope.launch {
            superviseWatch(now = { testScheduler.currentTime }) {
                startedAt += testScheduler.currentTime
                when (startedAt.size) {
                    1 -> error("boom")
                    2 -> { kotlinx.coroutines.delay(600_000L); error("late boom") }
                    else -> awaitCancellation()
                }
            }
        }
        testScheduler.advanceTimeBy(700_000L)
        testScheduler.runCurrent()
        assertEquals(listOf(0L, 5_000L, 610_000L), startedAt)
    }
}
