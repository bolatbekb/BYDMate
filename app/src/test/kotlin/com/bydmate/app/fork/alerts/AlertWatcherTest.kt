package com.bydmate.app.fork.alerts

import com.bydmate.app.fork.alerts.center.AlertsConfig
import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.model.AlertValue
import com.bydmate.app.fork.alerts.model.ScalarUnit
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.watch.PopupBatch
import com.bydmate.app.fork.alerts.watch.watchAlerts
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

    @Test fun `the watch survives a throwing active flow and pops after it is resubscribed`() = runTest {
        var subscriptions = 0
        val active = flow<List<Alert>> {
            subscriptions++
            if (subscriptions == 1) error("boom")
            emit(listOf(crit))
        }
        val config = MutableStateFlow(AlertsConfig(emptyMap(), storageWarnPercent = 10, background = true))
        val shown = mutableListOf<PopupBatch>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            watchAlerts(active, config) { shown += it; true }
        }
        assertTrue(job.isActive)
        assertTrue(shown.isEmpty())
        config.value = config.value.copy(background = false)
        config.value = config.value.copy(background = true)
        assertTrue(job.isActive)
        assertEquals(listOf(crit), shown.map { it.top })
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
}
