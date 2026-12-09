package com.bydmate.app.ui.home.bricks

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The status line's «Онлайн» (owner 2026-12-09): the car link up and fresh data, as on the Graphite home; demo always. */
class BricksOnlineTest {
    private val now = 1_000_000L

    @Test fun onlineWhileFreshDataComesIn() {
        assertTrue(bricksOnline(demo = false, connected = true, lastDataAtMs = now - 5_000, nowMs = now))
        assertTrue(bricksOnline(demo = false, connected = true, lastDataAtMs = now - 90_000, nowMs = now))
    }

    @Test fun offlineWhenTheLinkIsDownOrTheDataStale() {
        assertFalse(bricksOnline(demo = false, connected = false, lastDataAtMs = now - 1_000, nowMs = now))
        assertFalse(bricksOnline(demo = false, connected = true, lastDataAtMs = now - 91_000, nowMs = now))
        assertFalse(bricksOnline(demo = false, connected = true, lastDataAtMs = 0L, nowMs = now))
    }

    @Test fun theDemoIsAlwaysOnline() {
        assertTrue(bricksOnline(demo = true, connected = false, lastDataAtMs = 0L, nowMs = now))
    }
}
