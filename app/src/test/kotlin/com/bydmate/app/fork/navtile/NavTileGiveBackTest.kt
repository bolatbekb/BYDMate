package com.bydmate.app.fork.navtile

import com.bydmate.bricks.NavTask
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavTileGiveBackTest {
    /** A helper that answers [states] in turn to each state read and records every command. */
    private class FakeHelper(private val moved: Boolean = true, vararg states: NavTask?) {
        private val answers = ArrayDeque(states.toList())
        val calls = mutableListOf<String>()
        val ops = GiveBackOps(
            move = { id -> calls += "move $id"; moved },
            state = { answers.removeFirstOrNull() },
            fullscreen = { id -> calls += "fullscreen $id"; true },
            clearBounds = { id -> calls += "bounds $id"; true },
        )
    }

    @Test fun fullscreenAfterTheMoveNeedsNoModeChange() = runTest {
        val h = FakeHelper(true, NavTask(7, 1, 0))
        assertTrue(giveBackCore(7, h.ops))
        assertEquals(listOf("move 7", "bounds 7"), h.calls)
    }

    @Test fun aWindowedTaskIsMadeFullscreen() = runTest {
        val h = FakeHelper(true, NavTask(7, 6, 0), NavTask(7, 1, 0))
        assertTrue(giveBackCore(7, h.ops))
        assertEquals(listOf("move 7", "fullscreen 7", "bounds 7"), h.calls)
    }

    // review 2026-12-13: on DiLink 5 the helper's fullscreen may remove and relaunch the task — a new id
    @Test fun aRelaunchedTaskGetsItsBoundsByItsNewId() = runTest {
        val h = FakeHelper(true, NavTask(7, 6, 0), NavTask(9, 1, 0))
        assertTrue(giveBackCore(7, h.ops))
        assertEquals(listOf("move 7", "fullscreen 7", "bounds 9"), h.calls)
    }

    @Test fun aFailedMoveStopsThere() = runTest {
        val h = FakeHelper(false)
        assertFalse(giveBackCore(7, h.ops))
        assertEquals(listOf("move 7"), h.calls)
    }

    @Test fun doneOnlyWhenItStandsFullscreenOnTheMainScreen() = runTest {
        assertFalse(giveBackCore(7, FakeHelper(true, NavTask(7, 6, 0), NavTask(7, 6, 0)).ops)) // still windowed
        assertFalse(giveBackCore(7, FakeHelper(true, null).ops)) // the helper did not answer
        assertFalse(giveBackCore(7, FakeHelper(true, NavTask(7, 1, 42)).ops)) // not on the main screen
    }
}
