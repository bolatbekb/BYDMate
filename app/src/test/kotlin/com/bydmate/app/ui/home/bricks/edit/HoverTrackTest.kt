package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.ui.geometry.Offset
import com.bydmate.app.ui.home.bricks.CellSize
import com.bydmate.bricks.CellRect
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HoverTrackTest {
    private val own = CellRect(0, 0, 3, 2)
    private val a = CellRect(3, 0, 3, 2)
    private val b = CellRect(4, 0, 3, 2)

    /** Back on its own cells the drag tells its own rect (empty preview), never null: only the end does. */
    @Test fun hoverToldOnlyOnChange() {
        val told = mutableListOf<CellRect?>()
        val t = HoverTrack()
        t.at(own) { told += it }
        t.at(a) { told += it }
        t.at(a) { told += it }
        t.at(b) { told += it }
        t.at(own) { told += it }
        t.at(own) { told += it }
        assertEquals(listOf(own, a, b, own), told)
    }

    @Test fun hoverEndsWithNullOnce() {
        val told = mutableListOf<CellRect?>()
        val t = HoverTrack()
        t.at(a) { told += it }
        t.end { told += it }
        t.end { told += it }
        assertEquals(listOf(a, null), told)
        // A new drag starts clean.
        t.at(a) { told += it }
        assertEquals(listOf(a, null, a), told)
    }

    /**
     * A finger hesitating on the line between its own cells and a target, faster than the delay: the drag
     * tells own and target in turn, each cancels the wait, the settled preview is never cleared and the
     * shown one never drops.
     */
    @Test fun ownLineJitterKeepsThePreview() = runTest {
        val t = HoverTrack()
        var hover: CellRect? = null
        var settled: CellRect? = a
        var job = launch { }
        val shown = mutableListOf<CellRect?>()
        for (to in listOf(own, a, own, a)) {
            t.at(to) { h ->
                hover = h
                job.cancel()
                job = launch { settleHover(h, 150L) { settled = it } }
            }
            advanceTimeBy(40L)
            runCurrent()
            shown += shownHover(hover, settled)
        }
        assertEquals(listOf(a, a, a, a), shown)
        assertEquals(a, settled)
        job.cancel()
    }

    @Test fun hoverSettlesAfterTheDelay() = runTest {
        var settled: String? = null
        launch { settleHover("a", 150L) { settled = it } }
        advanceTimeBy(149L)
        runCurrent()
        assertNull(settled)
        advanceTimeBy(1L)
        runCurrent()
        assertEquals("a", settled)
    }

    @Test fun nullSettlesAtOnce() = runTest {
        var settled: String? = "a"
        settleHover<String>(null, 150L) { settled = it }
        assertNull(settled)
    }

    /** A finger crossing a line faster than the delay: each move cancels the wait, nothing new settles. */
    @Test fun jitterKeepsTheSettledHover() = runTest {
        var settled: String? = "a"
        var job = launch { settleHover("b", 150L) { settled = it } }
        repeat(10) { i ->
            advanceTimeBy(100L)
            runCurrent()
            job.cancel()
            job = launch { settleHover(if (i % 2 == 0) "a" else "b", 150L) { settled = it } }
        }
        assertEquals("a", settled)
        job.cancel()
    }

    @Test fun shownHoverDropsWithTheLiveOne() {
        assertEquals("a", shownHover("b", "a"))
        assertNull(shownHover<String>(null, "a"))
        assertNull(shownHover("a", null))
    }

    /** A drop mid-glide: the brick is drawn where it stood, relative to its new box; unshifted ones snap. */
    @Test fun landedShiftKeepsTheBrickInPlace() {
        val c = CellSize(160f, 120f)
        val was = CellRect(3, 0, 3, 2)
        val now = CellRect(0, 2, 3, 2)
        // Halfway to the preview: old box + (-240, 120) == new box + (240, -120).
        assertEquals(Offset(240f, -120f), landedShift(Offset(-240f, 120f), was, now, c, Offset.Zero))
        // The glide had finished: it stands exactly on its new box.
        assertEquals(Offset.Zero, landedShift(pushShift(was, now, c), was, now, c, Offset.Zero))
        // Not shifted (dragged brick, resize, undo): the goal at once.
        assertEquals(Offset(5f, 6f), landedShift(Offset.Zero, was, now, c, Offset(5f, 6f)))
    }

    @Test fun pushShiftInPx() {
        val c = CellSize(160f, 120f)
        assertEquals(Offset.Zero, pushShift(a, null, c))
        assertEquals(Offset.Zero, pushShift(a, a, c))
        assertEquals(Offset(-480f, 240f), pushShift(a, CellRect(0, 2, 3, 2), c))
    }
}
