package com.bydmate.app.fork.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ForkNavRequestTest {
    @Before fun reset() {
        ForkNavRequest.takeTab()
        ForkNavRequest.takeSettingsSection()
    }

    @Test fun `openAlerts sets both requests`() {
        ForkNavRequest.openAlerts()
        assertEquals("settings", ForkNavRequest.tab.value)
        assertEquals("ALERTS", ForkNavRequest.settingsSection.value)
    }

    @Test fun `take clears the request`() {
        ForkNavRequest.openAlerts()
        assertEquals("settings", ForkNavRequest.takeTab())
        assertNull(ForkNavRequest.takeTab())
        assertEquals("ALERTS", ForkNavRequest.takeSettingsSection())
        assertNull(ForkNavRequest.takeSettingsSection())
        assertNull(ForkNavRequest.tab.value)
    }
}
