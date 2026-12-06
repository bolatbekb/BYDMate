package com.bydmate.app.fork.cells.collect

import com.bydmate.app.fork.cells.data.CarProfile
import com.bydmate.app.fork.cells.data.CellsConfig
import com.bydmate.app.fork.cells.data.CellsError
import com.bydmate.app.fork.cells.data.CellsSettings
import com.bydmate.app.fork.cells.data.CheckView
import com.bydmate.app.fork.cells.data.StreamState
import com.bydmate.app.split.fakeSplitSharedPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CellsAutoStopTest {

    @Test
    fun `no-stream means not found, unsupported means malformed, everything else is no stop`() {
        assertEquals(CellsError.NOT_FOUND, cellsAutoStopReason(StreamState.NO_STREAM))
        assertEquals(CellsError.MALFORMED, cellsAutoStopReason(StreamState.UNSUPPORTED))
        for (s in listOf(
            StreamState.IDLE, StreamState.CONNECTING, StreamState.OK,
            StreamState.HELPER_MISSING, StreamState.HELPER_OUTDATED, StreamState.LISTEN_FAILED,
        )) {
            assertNull("no auto-stop on $s", cellsAutoStopReason(s))
        }
    }

    @Test
    fun `error persists in config and survives a collect-off but clears on re-enable`() {
        val settings = CellsSettings(fakeSplitSharedPrefs(mutableMapOf()))
        assertNull(settings.config.value.error)

        settings.setError(CellsError.NOT_FOUND)
        assertEquals(CellsError.NOT_FOUND, settings.config.value.error)

        settings.setCollect(false)
        assertEquals("stays after auto-stop", CellsError.NOT_FOUND, settings.config.value.error)

        settings.setCollect(true)
        assertNull("re-enabling clears the error and retries the stream", settings.config.value.error)
    }

    private val grace = CellAutoStop.NO_STREAM_GRACE_MS

    private fun cfg(collect: Boolean, error: CellsError? = null) =
        CellsConfig(CarProfile.NONE, collect, 30, CheckView.WHAT_TO_DO, error)

    @Test
    fun `malformed stops at once in background`() {
        val auto = CellAutoStop()
        assertEquals(CellsError.MALFORMED, auto.decide(CellsError.MALFORMED, cfg(collect = true), windowOpen = false, nowMs = 0L))
    }

    @Test
    fun `not-found waits the grace after background collection arms, then stops`() {
        val auto = CellAutoStop()
        assertNull("within grace", auto.decide(CellsError.NOT_FOUND, cfg(collect = true), windowOpen = false, nowMs = 0L))
        assertNull("still within grace", auto.decide(CellsError.NOT_FOUND, cfg(collect = true), windowOpen = false, nowMs = grace - 1))
        assertEquals("grace elapsed", CellsError.NOT_FOUND, auto.decide(CellsError.NOT_FOUND, cfg(collect = true), windowOpen = false, nowMs = grace))
    }

    @Test
    fun `an open diagnostics window is never auto-stopped`() {
        val auto = CellAutoStop()
        // collection on, window open, long past any grace: neither a no-stream nor a malformed reason cuts it
        assertNull(auto.decide(CellsError.NOT_FOUND, cfg(collect = true), windowOpen = true, nowMs = 10 * grace))
        assertNull(auto.decide(CellsError.MALFORMED, cfg(collect = true), windowOpen = true, nowMs = 10 * grace))
    }

    @Test
    fun `closing the window with collection still on arms a fresh grace, no instant stop`() {
        val auto = CellAutoStop()
        // active session: window open → never cut, even long past the grace
        assertNull("window open is never cut", auto.decide(CellsError.NOT_FOUND, cfg(collect = true), windowOpen = true, nowMs = 10 * grace))
        // window closes with collection still on → background collection begins → a fresh grace, not an instant stop
        assertNull("fresh grace when background collection begins", auto.decide(CellsError.NOT_FOUND, cfg(collect = true), windowOpen = false, nowMs = 10 * grace))
        assertEquals("stops once the fresh grace elapses", CellsError.NOT_FOUND, auto.decide(CellsError.NOT_FOUND, cfg(collect = true), windowOpen = false, nowMs = 11 * grace))
    }

    @Test
    fun `collection off is never auto-stopped`() {
        val auto = CellAutoStop()
        assertNull(auto.decide(CellsError.NOT_FOUND, cfg(collect = false), windowOpen = false, nowMs = 10 * grace))
        assertNull(auto.decide(CellsError.MALFORMED, cfg(collect = false), windowOpen = false, nowMs = 10 * grace))
    }

    @Test
    fun `an already-recorded reason is not repeated`() {
        val auto = CellAutoStop()
        assertNull(auto.decide(CellsError.MALFORMED, cfg(collect = true, error = CellsError.MALFORMED), windowOpen = false, nowMs = 0L))
    }
}
