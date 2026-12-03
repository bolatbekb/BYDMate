package com.bydmate.app.fork.alerts

import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.model.AlertValue
import com.bydmate.app.fork.alerts.model.ScalarUnit
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.watch.PopupPicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PopupPickerTest {

    private fun alert(id: AlertSourceId, severity: Severity, item: String = "") =
        Alert(id, item, severity, firstSeenMs = 0L, value = AlertValue.Scalar(1.0, ScalarUnit.VOLT))

    @Test fun `same alert an hour later pops once`() {
        val picker = PopupPicker()
        val a = alert(AlertSourceId.VOLT_12V, Severity.CRITICAL)
        assertNotNull(picker.pick(listOf(a), Severity.CRITICAL))
        assertNull(picker.pick(listOf(a), Severity.CRITICAL))
        assertNull(picker.pick(listOf(a.copy(firstSeenMs = 3_600_000L)), Severity.CRITICAL))
    }

    @Test fun `a cleared alert coming back does not pop again`() {
        val picker = PopupPicker()
        val a = alert(AlertSourceId.VOLT_12V, Severity.CRITICAL)
        picker.pick(listOf(a), Severity.CRITICAL)
        picker.pick(emptyList(), Severity.CRITICAL)
        assertNull(picker.pick(listOf(a), Severity.CRITICAL))
    }

    @Test fun `escalation to critical pops again`() {
        val picker = PopupPicker()
        val w = alert(AlertSourceId.TYRE_PRESSURE, Severity.WARNING, "fl")
        assertNotNull(picker.pick(listOf(w), Severity.WARNING))
        val batch = picker.pick(listOf(w.copy(severity = Severity.CRITICAL)), Severity.WARNING)
        assertEquals(Severity.CRITICAL, batch?.top?.severity)
    }

    @Test fun `warning is not popped at critical level`() {
        assertNull(PopupPicker().pick(listOf(alert(AlertSourceId.VOLT_12V, Severity.WARNING)), Severity.CRITICAL))
    }

    @Test fun `warning is popped at warning level`() {
        assertNotNull(PopupPicker().pick(listOf(alert(AlertSourceId.VOLT_12V, Severity.WARNING)), Severity.WARNING))
    }

    @Test fun `info never pops`() {
        val picker = PopupPicker()
        val i = alert(AlertSourceId.VOLT_12V, Severity.INFO)
        assertNull(picker.pick(listOf(i), Severity.WARNING))
        assertNull(picker.pick(listOf(i), Severity.INFO))
    }

    @Test fun `three new at once is one batch with more 2`() {
        val list = listOf(
            alert(AlertSourceId.BATTERY_TEMP, Severity.CRITICAL),
            alert(AlertSourceId.VOLT_12V, Severity.CRITICAL),
            alert(AlertSourceId.TYRE_PRESSURE, Severity.WARNING, "fl"),
        )
        val batch = PopupPicker().pick(list, Severity.WARNING)!!
        assertEquals(list[0], batch.top)
        assertEquals(2, batch.more)
    }

    @Test fun `an alert below the level is not marked shown and can pop after the level drops`() {
        val picker = PopupPicker()
        val w = alert(AlertSourceId.VOLT_12V, Severity.WARNING)
        assertNull(picker.pick(listOf(w), Severity.CRITICAL))
        assertNotNull(picker.pick(listOf(w), Severity.WARNING))
    }

    @Test fun `a batch that failed to show can pop again`() {
        val picker = PopupPicker()
        val list = listOf(
            alert(AlertSourceId.BATTERY_TEMP, Severity.CRITICAL),
            alert(AlertSourceId.VOLT_12V, Severity.CRITICAL),
        )
        val failed = picker.pick(list, Severity.CRITICAL)!!
        picker.unmark(failed)
        val again = picker.pick(list, Severity.CRITICAL)
        assertEquals(list[0], again?.top)
        assertEquals(1, again?.more)
        assertNull(picker.pick(list, Severity.CRITICAL))
    }

    @Test fun `unmarking a failed escalation keeps the earlier level shown`() {
        val picker = PopupPicker()
        val w = alert(AlertSourceId.VOLT_12V, Severity.WARNING)
        picker.pick(listOf(w), Severity.WARNING)
        val c = w.copy(severity = Severity.CRITICAL)
        picker.unmark(picker.pick(listOf(c), Severity.WARNING)!!)
        assertNull(picker.pick(listOf(w), Severity.WARNING))
        assertNotNull(picker.pick(listOf(c), Severity.WARNING))
    }
}
