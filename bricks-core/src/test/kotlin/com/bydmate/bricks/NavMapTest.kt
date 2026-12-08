package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavMapTest {
    private val ours = 42
    private val onMain = NavTask(7, 1, 0)
    private val notRunning = NavTask(-1, 0, 0)
    private fun input(
        task: NavTask? = onMain, visible: Boolean = true, projection: Boolean = false, auto: Boolean = false,
        tried: Boolean = false, busy: Boolean = false, display: Int? = ours,
    ) = NavMapInput(visible, projection, task, display, auto, tried, busy)

    private fun d(i: NavMapInput) = NavMap.decide(i)

    @Test fun onOurDisplayIsLive() = assertEquals(NavMapAction.NONE to NavMapShown.LIVE, d(input(NavTask(7, 1, ours))))

    @Test fun visibleOnTheMainScreenIsTakenOnce() {
        assertEquals(NavMapAction.TAKE to NavMapShown.OPENING, d(input()))
        assertEquals(NavMapAction.NONE to NavMapShown.FAILED, d(input(tried = true))) // no retry «вдогонку»
    }

    @Test fun neverFightsTheCluster() {
        assertEquals(NavMapAction.NONE to NavMapShown.ON_CLUSTER, d(input(projection = true)))
        assertEquals(NavMapAction.NONE to NavMapShown.ON_CLUSTER, d(input(NavTask(7, 1, 3)))) // another display
    }

    @Test fun neverFightsASplit() {
        for (mode in listOf(3, 4, 5, 6)) {
            assertEquals(NavMapAction.NONE to NavMapShown.IN_SPLIT, d(input(NavTask(7, mode, 0))))
        }
    }

    @Test fun notRunningStartsOnlyWithTheSetting() {
        assertEquals(NavMapAction.NONE to NavMapShown.NOT_RUNNING, d(input(notRunning)))
        assertEquals(NavMapAction.TAKE to NavMapShown.OPENING, d(input(notRunning, auto = true)))
        assertEquals(NavMapAction.NONE to NavMapShown.FAILED, d(input(notRunning, auto = true, tried = true)))
    }

    @Test fun hiddenMovesNothing() {
        assertEquals(NavMapAction.NONE, d(input(visible = false)).first)
        assertEquals(NavMapAction.NONE, d(input(notRunning, visible = false, auto = true)).first)
    }

    @Test fun busyAndSilentHelper() {
        assertEquals(NavMapAction.NONE to NavMapShown.OPENING, d(input(busy = true)))
        assertEquals(NavMapAction.NONE to NavMapShown.FAILED, d(input(task = null)))
    }

    @Test fun withoutOurDisplayATaskOnTheMainScreenIsStillTaken() =
        assertEquals(NavMapAction.TAKE to NavMapShown.OPENING, d(input(display = null)))

    @Test fun liveBrickIsTheFirstMap() {
        fun b(id: String, type: String) = BrickInstance(id, type, STANDARD_DESIGN, CellRect(0, 0, 6, 6))
        val layout = BrickLayout(
            pages = listOf(
                BrickPage("p1", listOf(b("c", BrickTypes.CLOCK))),
                BrickPage("p2", listOf(b("m1", BrickTypes.NAV_MAP), b("m2", BrickTypes.NAV_MAP))),
            ),
        )
        assertEquals("m1", NavMap.liveBrickId(layout))
        assertNull(NavMap.liveBrickId(BrickLayout(pages = listOf(BrickPage("p", listOf(b("c", BrickTypes.CLOCK)))))))
    }

    @Test fun givesBackOnlyWhenBydmateReallyLeft() {
        assertTrue(NavMap.returnOnStop(1500, interactive = true, onOurDisplay = true))
        assertFalse(NavMap.returnOnStop(1000, interactive = true, onOurDisplay = true))  // a short stop
        assertFalse(NavMap.returnOnStop(5000, interactive = false, onOurDisplay = true)) // the car went to sleep
        assertFalse(NavMap.returnOnStop(5000, interactive = true, onOurDisplay = false)) // not ours any more
    }

    @Test fun releasesOnlyOurOwnStaleDisplay() {
        assertEquals(9, NavMap.staleToRelease(9, mapOf(9 to NavMap.VD_NAME)))
        assertNull(NavMap.staleToRelease(9, mapOf(9 to "BYDMateCluster"))) // the id now belongs to someone else
        assertNull(NavMap.staleToRelease(9, emptyMap()))
        assertNull(NavMap.staleToRelease(null, mapOf(9 to NavMap.VD_NAME)))
    }

    @Test fun theTileTakesHalfThePageOnly() {
        val spec = BrickTypes.byId(BrickTypes.NAV_MAP)!!
        assertEquals(listOf(BrickSize.C6x6), spec.sizes)
        assertTrue(spec.custom)
        assertFalse(spec.phevOnly)
        assertFalse(BrickSize.C6x6 in BrickSize.COMMON)
        assertFalse(BrickSize.C12x6 in BrickSize.COMMON)
    }

    @Test fun autoLaunchIsOffByDefault() {
        assertFalse(navMapAuto(emptyMap()))
        assertTrue(navMapAuto(mapOf(NavMap.KEY_AUTO to "1")))
    }
}
