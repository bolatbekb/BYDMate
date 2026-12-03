package com.bydmate.app.fork.alerts

import com.bydmate.app.fork.alerts.center.AlertCenter
import com.bydmate.app.fork.alerts.center.AlertSettings
import com.bydmate.app.fork.alerts.center.AlertsStatus
import com.bydmate.app.fork.alerts.center.liveFresh
import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.model.AlertValue
import com.bydmate.app.fork.alerts.model.ScalarUnit
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.source.AlertSource
import com.bydmate.app.fork.alerts.source.Readiness
import com.bydmate.app.fork.alerts.source.ReadinessHint
import com.bydmate.app.fork.alerts.source.StubAlertSource
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AlertCenterTest {

    private class FakeSource(override val id: AlertSourceId, private val list: List<Alert>) : AlertSource {
        override fun alerts(): Flow<List<Alert>> = flowOf(list)
    }

    private fun alert(id: AlertSourceId, severity: Severity, firstSeen: Long) =
        Alert(id, itemKey = "", severity, firstSeen, AlertValue.Scalar(1.0, ScalarUnit.VOLT))

    private val storageWarn = alert(AlertSourceId.STORAGE_FREE, Severity.WARNING, 10L)
    private val voltCrit = alert(AlertSourceId.VOLT_12V, Severity.CRITICAL, 20L)
    private val batteryWarn = alert(AlertSourceId.BATTERY_TEMP, Severity.WARNING, 5L)

    private fun sources() = setOf(
        FakeSource(AlertSourceId.STORAGE_FREE, listOf(storageWarn)),
        FakeSource(AlertSourceId.VOLT_12V, listOf(voltCrit)),
        FakeSource(AlertSourceId.BATTERY_TEMP, listOf(batteryWarn)),
    )

    @Test fun `active merges and sorts critical first then by block`() = runTest {
        val center = AlertCenter(sources(), AlertSettings(fakePrefs()), backgroundScope, now = { 100L })
        val active = center.active.first { it.size == 3 }
        assertEquals(listOf(AlertSourceId.VOLT_12V, AlertSourceId.STORAGE_FREE, AlertSourceId.BATTERY_TEMP), active.map { it.sourceId })
    }

    @Test fun `the settings filter removes a disabled source`() = runTest {
        val settings = AlertSettings(fakePrefs())
        settings.setEnabled(AlertSourceId.VOLT_12V, false)
        val center = AlertCenter(sources(), settings, backgroundScope, now = { 100L })
        val active = center.active.first { it.isNotEmpty() && it.none { a -> a.sourceId == AlertSourceId.VOLT_12V } }
        assertEquals(listOf(AlertSourceId.STORAGE_FREE, AlertSourceId.BATTERY_TEMP), active.map { it.sourceId })
    }

    @Test fun `history records each active alert once with the time it appeared`() = runTest {
        val center = AlertCenter(sources(), AlertSettings(fakePrefs()), backgroundScope, now = { 777L })
        center.active.first { it.size == 3 }
        assertEquals(3, center.history.value.size)
        center.history.value.forEach { assertEquals(777L, it.atMs) }
    }

    @Test fun `readiness map carries each source's state`() = runTest {
        val center = AlertCenter(
            setOf(FakeSource(AlertSourceId.STORAGE_FREE, emptyList()), StubAlertSource(AlertSourceId.COOLANT_TEMP)),
            AlertSettings(fakePrefs()), backgroundScope, now = { 100L },
        )
        assertEquals(
            mapOf(
                AlertSourceId.STORAGE_FREE to Readiness.Working,
                AlertSourceId.COOLANT_TEMP to Readiness.Unavailable(ReadinessHint.SOON),
            ),
            center.readiness.first(),
        )
    }

    // fork: center status
    @Test fun `status is Loading before the first value`() = runTest {
        val never = object : AlertSource {
            override val id = AlertSourceId.STORAGE_FREE
            override fun alerts(): Flow<List<Alert>> = kotlinx.coroutines.flow.emptyFlow()
        }
        val center = AlertCenter(setOf(never), AlertSettings(fakePrefs()), backgroundScope, now = { 1L })
        val seen = mutableListOf<AlertsStatus>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { center.status.collect { seen += it } }
        assertEquals(listOf<AlertsStatus>(AlertsStatus.Loading), seen)
    }

    @Test fun `empty list with stale data is NoData`() = runTest {
        val center = AlertCenter(
            setOf(FakeSource(AlertSourceId.STORAGE_FREE, emptyList())), AlertSettings(fakePrefs()),
            backgroundScope, now = { 1L }, fresh = flowOf(false),
        )
        assertEquals(AlertsStatus.NoData, center.status.first { it != AlertsStatus.Loading })
    }

    @Test fun `empty list with fresh data is Ok empty`() = runTest {
        val center = AlertCenter(
            setOf(FakeSource(AlertSourceId.STORAGE_FREE, emptyList())), AlertSettings(fakePrefs()),
            backgroundScope, now = { 1L }, fresh = flowOf(true),
        )
        assertEquals(AlertsStatus.Ok(emptyList()), center.status.first { it != AlertsStatus.Loading })
    }

    @Test fun `non empty list with stale data is still Ok`() = runTest {
        val center = AlertCenter(
            setOf(FakeSource(AlertSourceId.STORAGE_FREE, listOf(storageWarn))), AlertSettings(fakePrefs()),
            backgroundScope, now = { 1L }, fresh = flowOf(false),
        )
        assertEquals(AlertsStatus.Ok(listOf(storageWarn)), center.status.first { it != AlertsStatus.Loading })
    }

    // fork: one failing source must not kill the merged flow
    @Test fun `a throwing source does not stop the others`() = runTest {
        val broken = object : AlertSource {
            override val id = AlertSourceId.COOLANT_TEMP
            override fun alerts(): Flow<List<Alert>> = kotlinx.coroutines.flow.flow { error("boom") }
        }
        val center = AlertCenter(
            setOf(broken, FakeSource(AlertSourceId.VOLT_12V, listOf(voltCrit))),
            AlertSettings(fakePrefs()), backgroundScope, now = { 1L },
        )
        assertEquals(listOf(voltCrit), center.active.first { it.isNotEmpty() })
    }

    @Test fun `status after resubscribe is Loading until a new value`() = runTest {
        var subscriptions = 0
        val source = object : AlertSource {
            override val id = AlertSourceId.STORAGE_FREE
            override fun alerts(): Flow<List<Alert>> = flow {
                subscriptions++
                if (subscriptions == 1) emit(listOf(storageWarn))
                awaitCancellation()
            }
        }
        val center = AlertCenter(setOf(source), AlertSettings(fakePrefs()), backgroundScope, now = { 1L })
        val first = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { center.status.collect {} }
        assertEquals(AlertsStatus.Ok(listOf(storageWarn)), center.status.first { it != AlertsStatus.Loading })
        first.cancel()
        testScheduler.advanceTimeBy(6_000L)
        testScheduler.runCurrent()
        val seen = mutableListOf<AlertsStatus>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { center.status.collect { seen += it } }
        testScheduler.runCurrent()
        assertEquals(2, subscriptions)
        assertEquals(listOf<AlertsStatus>(AlertsStatus.Loading), seen)
    }

    @Test fun `a failing source is retried and its alerts come back`() = runTest {
        var subscriptions = 0
        val flaky = object : AlertSource {
            override val id = AlertSourceId.VOLT_12V
            override fun alerts(): Flow<List<Alert>> = flow {
                subscriptions++
                if (subscriptions == 1) error("boom")
                emit(listOf(voltCrit))
                awaitCancellation()
            }
        }
        val center = AlertCenter(setOf(flaky), AlertSettings(fakePrefs()), backgroundScope, now = { 1L })
        backgroundScope.launch { center.active.collect {} }
        testScheduler.advanceTimeBy(4_000L)
        testScheduler.runCurrent()
        assertEquals(emptyList<Alert>(), center.active.value)
        testScheduler.advanceTimeBy(2_000L)
        testScheduler.runCurrent()
        assertEquals(listOf(voltCrit), center.active.value)
    }

    @Test fun `a source throwing TimeoutCancellationException is retried`() = runTest {
        var subscriptions = 0
        val slow = object : AlertSource {
            override val id = AlertSourceId.VOLT_12V
            override fun alerts(): Flow<List<Alert>> = flow {
                subscriptions++
                if (subscriptions == 1) kotlinx.coroutines.withTimeout(1_000L) { awaitCancellation() }
                emit(listOf(voltCrit))
                awaitCancellation()
            }
        }
        val center = AlertCenter(setOf(slow), AlertSettings(fakePrefs()), backgroundScope, now = { 1L })
        backgroundScope.launch { center.active.collect {} }
        testScheduler.advanceTimeBy(7_000L)
        testScheduler.runCurrent()
        assertEquals(2, subscriptions)
        assertEquals(listOf(voltCrit), center.active.value)
    }

    @Test fun `liveFresh rule`() {
        assertEquals(false, liveFresh({ 0L }, { 5_000L }))
        assertEquals(true, liveFresh({ 1_000L }, { 5_000L }))
        assertEquals(false, liveFresh({ 1_000L }, { 11_000L }))
    }
}
