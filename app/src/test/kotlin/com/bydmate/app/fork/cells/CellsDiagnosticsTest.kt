package com.bydmate.app.fork.cells

import com.bydmate.app.fork.cells.data.StreamState
import com.bydmate.app.fork.cells.data.StreamStatus
import com.bydmate.app.fork.cells.stream.CellStreamAssembler
import com.bydmate.app.fork.cells.stream.CellTx
import com.bydmate.app.fork.cells.stream.feedFixture
import com.bydmate.app.fork.cells.stream.feedPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The battery check's lines in the diagnostic dump. */
class CellsDiagnosticsTest {

    @Test fun `collection off and no snapshot`() {
        val lines = CellsDiagnostics.lines(collectOn = false, status = StreamStatus(StreamState.IDLE), snap = null, elapsedNowMs = 0L)

        assertEquals("--- cells stream (fork) ---", lines[0])
        assertEquals("collect=off state=IDLE detail=-", lines[1])
        assertEquals("snapshot: (none yet)", lines[2])
        assertEquals(3, lines.size)
    }

    @Test fun `no frames shows zero and a dash`() {
        val snap = CellStreamAssembler { 50_000L }.snapshot(true, CellTx.REG_OK, 40_000L)
            .copy(listener = CellTx.LISTENER_PROXY, buffers = 0L)

        val lines = CellsDiagnostics.lines(true, StreamStatus(StreamState.NO_STREAM), snap, elapsedNowMs = 53_000L)

        assertEquals("collect=on state=NO_STREAM detail=-", lines[1])
        assertEquals("snapshot: age_s=3 listening=true registration=${CellTx.REG_OK}", lines[2])
        assertEquals("listener=proxy buffers=0", lines[3])
        assertEquals("frames=0 rejected=0 last_frame_age_s=-", lines[4])
        assertEquals("declared cells=-1 probes=-1 seen cells=0 probes=0", lines[5])
    }

    @Test fun `a full pack counts the seen cells and probes`() {
        val a = CellStreamAssembler { 1_000L }
        feedPack(a, cells = 184, probes = 24)
        val snap = a.snapshot(true, CellTx.REG_OK, 0L).copy(listener = CellTx.LISTENER_LOCKED, buffers = 500L)

        val lines = CellsDiagnostics.lines(true, StreamStatus(StreamState.OK), snap, elapsedNowMs = snap.nowMs)

        assertEquals("listener=subclass locked buffers=500", lines[3])
        assertTrue(lines[4], lines[4].startsWith("frames=${snap.frames} "))
        assertEquals("declared cells=184 probes=24 seen cells=184 probes=24", lines[5])
    }

    @Test fun `an older daemon prints unknown listener and no buffers`() {
        val snap = feedFixture().snapshot(true, CellTx.REG_OK, 0L)

        val lines = CellsDiagnostics.lines(true, StreamStatus(StreamState.OK), snap, elapsedNowMs = snap.nowMs)

        assertEquals("listener=unknown buffers=-", lines[3])
    }

    @Test fun `unsupported pack prints its reported counts`() {
        val status = StreamStatus(StreamState.UNSUPPORTED, reportedCells = 255, reportedProbes = 40, detail = "count")

        val lines = CellsDiagnostics.lines(true, status, null, 0L)

        assertEquals("collect=on state=UNSUPPORTED reported cells=255 probes=40 detail=count", lines[1])
    }
}
