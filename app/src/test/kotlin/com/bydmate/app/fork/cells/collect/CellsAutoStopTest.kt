package com.bydmate.app.fork.cells.collect

import com.bydmate.app.fork.cells.data.CellsError
import com.bydmate.app.fork.cells.data.CellsSettings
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
}
