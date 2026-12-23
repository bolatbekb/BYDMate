package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavMapTest {
    private val ours = 42
    private val onMain = NavTask(7, 1, 0)
    private val onOurs = NavTask(7, 1, ours)
    private val notRunning = NavTask(-1, 0, 0)

    @Suppress("LongParameterList")
    private fun look(
        task: NavTask? = onMain, prev: NavTask? = onMain, active: Boolean = true, always: Boolean = false,
        paused: Boolean = false, visible: Boolean = true, projection: Boolean = false, prevProjection: Boolean = false,
        inLayout: Boolean = true, auto: Boolean = false, asked: Boolean = false, mayTry: Boolean = true, busy: Boolean = false,
        ourDisplay: Int? = ours, ourStale: Set<Int> = emptySet(), desktop: Boolean = false,
    ) = NavMap.decide(
        NavHoldInput(
            inLayout, active, always, paused, visible, projection, task, prev, prevProjection, ourDisplay, auto, asked, mayTry, busy,
            ourStale, desktop,
        ),
    )

    private fun NavHoldDecision.pair() = action to shown

    @Test fun bydmateOnScreenTakesItAlways() {
        assertEquals(NavMapAction.TAKE to NavMapShown.OPENING, look().pair())
        assertEquals(NavMapAction.TAKE to NavMapShown.OPENING, look(visible = false).pair()) // any tab, the tile in the layout
        assertEquals(NavMapAction.NONE to NavMapShown.LIVE, look(onOurs).pair())
    }

    @Test fun noTileNoHold() {
        assertEquals(NavMapAction.NONE, look(inLayout = false).action)
        assertEquals(NavMapAction.GIVE_BACK, look(onOurs, inLayout = false).action)
    }

    // owner 2026-12-13: a move to the main screen puts the navigator on top — over whatever app the driver went to
    @Test fun bydmateLeftForAnotherAppKeepsIt() {
        assertEquals(NavMapAction.NONE to NavMapShown.LIVE, look(onOurs, active = false).pair())
        assertEquals(NavMapAction.NONE to NavMapShown.LIVE, look(onOurs, active = false, always = true).pair())
        assertEquals(NavMapAction.NONE, look(active = false).action) // on the main screen, BYDMate away: leave it
    }

    @Test fun theDesktopGivesItBackUnlessAlways() {
        assertEquals(NavMapAction.GIVE_BACK to NavMapShown.OPENING, look(onOurs, active = false, desktop = true).pair())
        assertEquals(NavMapAction.NONE to NavMapShown.LIVE, look(onOurs, active = false, always = true, desktop = true).pair())
        // BYDMate not yet counted as gone: still held
        assertEquals(NavMapAction.NONE to NavMapShown.LIVE, look(onOurs, desktop = true).pair())
        // the projection holds it, the desktop does not matter
        assertEquals(NavMapAction.NONE to NavMapShown.LIVE, look(onOurs, active = false, projection = true, desktop = true).pair())
    }

    @Test fun theDesktopCountsAfterTwoSeconds() {
        assertFalse(NavMap.desktopHeld(null, 10_000))
        assertFalse(NavMap.desktopHeld(10_000, 11_999))
        assertTrue(NavMap.desktopHeld(10_000, 12_000))
    }

    @Test fun desktopIsOneOfTheHomeApps() {
        val homes = setOf("com.byd.mycar", "com.android.launcher3")
        assertTrue(NavMap.isDesktop("com.byd.mycar", homes))
        assertFalse(NavMap.isDesktop("com.byd.avc", homes))
        assertFalse(NavMap.isDesktop(null, homes))
        assertFalse(NavMap.isDesktop("com.byd.mycar", emptySet())) // no desktop known: never «on the desktop»
    }

    @Test fun alwaysTakesItBackFromTheMainScreenAfterTheCluster() {
        // the projection put it back on the main screen: «always» takes it again — that is not the driver's open
        val d = look(onMain, prev = NavTask(7, 1, 3), active = false, always = true, prevProjection = true)
        assertEquals(NavMapAction.TAKE, d.action)
        assertFalse(d.paused)
    }

    @Test fun anExplicitOpenWinsOverAlways() {
        // it was on our display, now on the main screen, no projection: the driver opened it himself
        val d = look(onMain, prev = onOurs, active = false, always = true)
        assertEquals(NavMapAction.NONE, d.action)
        assertTrue(d.paused)
        // started by the driver while BYDMate was away
        assertTrue(look(onMain, prev = notRunning, active = false, always = true).paused)
        // the pause holds while BYDMate stays away…
        assertEquals(NavMapAction.NONE, look(onMain, prev = onMain, active = false, always = true, paused = true).action)
        // …and ends when BYDMate comes back: take it again
        val back = look(onMain, prev = onMain, active = true, always = true, paused = true)
        assertEquals(NavMapAction.TAKE, back.action)
        assertFalse(back.paused)
    }

    @Test fun neverFightsTheCluster() {
        assertEquals(NavMapAction.NONE to NavMapShown.ON_CLUSTER, look(projection = true).pair())
        assertEquals(NavMapAction.NONE to NavMapShown.ON_CLUSTER, look(NavTask(7, 1, 3)).pair())
        assertEquals(NavMapAction.NONE to NavMapShown.ON_CLUSTER, look(NavTask(7, 1, 3), always = true, active = false).pair())
        // the projection about to take it from our display: nothing moves
        assertEquals(NavMapAction.NONE, look(onOurs, projection = true, active = false).action)
    }

    @Test fun neverFightsASplit() {
        for (mode in listOf(3, 4, 5, 6)) {
            assertEquals(NavMapAction.NONE to NavMapShown.IN_SPLIT, look(NavTask(7, mode, 0)).pair())
            assertEquals(NavMapAction.NONE, look(NavTask(7, mode, 0), always = true, active = false).action)
        }
    }

    @Test fun failedTakesArePaced() {
        assertEquals(NavMapAction.NONE to NavMapShown.FAILED, look(mayTry = false).pair())
        assertEquals(NavMapAction.TAKE, look(mayTry = false, asked = true).action) // «Повторить»
        assertTrue(NavMap.mayTry(0, 0, 0))
        assertFalse(NavMap.mayTry(1, 1_000, 5_000))
        assertTrue(NavMap.mayTry(1, 1_000, 11_000))
        assertFalse(NavMap.mayTry(NavMap.MAX_FAILURES, 0, 1_000_000))
    }

    @Test fun notRunningStartsOnlyForTheTileOnScreen() {
        assertEquals(NavMapAction.NONE to NavMapShown.NOT_RUNNING, look(notRunning).pair())
        assertEquals(NavMapAction.TAKE, look(notRunning, auto = true).action)
        assertEquals(NavMapAction.TAKE, look(notRunning, asked = true).action)
        assertEquals(NavMapAction.NONE, look(notRunning, auto = true, visible = false).action) // never in the background
        assertEquals(NavMapAction.NONE to NavMapShown.FAILED, look(notRunning, auto = true, mayTry = false).pair())
    }

    @Test fun busyAndSilentHelper() {
        assertEquals(NavMapAction.NONE to NavMapShown.OPENING, look(busy = true).pair())
        assertEquals(NavMapAction.NONE to NavMapShown.FAILED, look(task = null).pair())
    }

    @Test fun leavingNeedsTheGraceAndTheScreenOn() {
        assertTrue(NavMap.hasLeft(1500, interactive = true))
        assertFalse(NavMap.hasLeft(1000, interactive = true))
        assertFalse(NavMap.hasLeft(5000, interactive = false)) // the car went to sleep
    }

    @Test fun liveBricksAreTheFirstTwo() {
        fun b(id: String, type: String, extra: Map<String, String> = emptyMap()) =
            BrickInstance(id, type, STANDARD_DESIGN, CellRect(0, 0, 6, 6), BrickSettings(extra = extra))
        val layout = BrickLayout(
            pages = listOf(
                BrickPage("p1", listOf(b("c", BrickTypes.CLOCK))),
                BrickPage("p2", listOf(b("m1", BrickTypes.NAV_MAP, mapOf(NavMap.KEY_ALWAYS to "1")), b("m2", BrickTypes.NAV_MAP))),
                BrickPage("p3", listOf(b("m3", BrickTypes.NAV_MAP))),
            ),
        )
        assertEquals(setOf("m1", "m2"), NavMap.liveBrickIds(layout))
        assertTrue(navMapAlways(NavMap.liveBricks(layout).first().settings.extra))
        assertEquals(3, NavMap.count(layout))
        assertTrue(NavMap.liveBrickIds(BrickLayout(pages = listOf(BrickPage("p", listOf(b("c", BrickTypes.CLOCK)))))).isEmpty())
    }

    @Test fun theTileAppIsChosenOrTheNavigatorForOldTiles() {
        assertEquals("nav", appTileApp(emptyMap(), "nav")) // a tile from before the choice
        assertNull(appTileApp(mapOf(NavMap.KEY_APP to ""), "nav")) // placed, nothing chosen yet
        assertEquals("music", appTileApp(mapOf(NavMap.KEY_APP to "music"), "nav"))
    }

    @Test fun aNewTileCarriesTheTwoChoices() {
        val keep = newAppTileExtra(giveBack = false, autoStart = true)
        assertTrue(navMapAlways(keep))
        assertTrue(navMapAuto(keep))
        assertNull(appTileApp(keep, "nav"))
        val give = newAppTileExtra(giveBack = true, autoStart = false)
        assertFalse(navMapAlways(give))
        assertFalse(navMapAuto(give))
    }

    @Test fun releasesOnlyOurOwnStaleDisplay() {
        assertEquals(9, NavMap.staleToRelease(9, mapOf(9 to NavMap.VD_NAME)))
        assertNull(NavMap.staleToRelease(9, mapOf(9 to "BYDMate_Cluster_VD")))
        assertNull(NavMap.staleToRelease(9, emptyMap()))
        assertNull(NavMap.staleToRelease(null, mapOf(9 to NavMap.VD_NAME)))
    }

    @Test fun theTileIsFullHeightInFiveWidths() {
        val spec = BrickTypes.byId(BrickTypes.NAV_MAP)!!
        assertEquals(listOf(BrickSize.C4x6, BrickSize.C5x6, BrickSize.C6x6, BrickSize.C7x6, BrickSize.C8x6), spec.sizes)
        assertTrue(spec.custom)
        assertFalse(spec.phevOnly)
        BrickSize.APP_TILE.forEach { assertFalse(it in BrickSize.COMMON) }
    }

    @Test fun settingsAreOffByDefault() {
        assertFalse(navMapAuto(emptyMap()))
        assertFalse(navMapAlways(emptyMap()))
        assertTrue(navMapAuto(mapOf(NavMap.KEY_AUTO to "1")))
        assertTrue(navMapAlways(mapOf(NavMap.KEY_ALWAYS to "1")))
    }

    // car test 2026-12-09: «Навигатор на приборке» once while it was not on the cluster
    @Test fun ourOwnOldDisplayIsNeverTheCluster() {
        val onOld = NavTask(7, 1, 41)
        // the tile made a new display (a new size) or the old one's release failed: the navigator is still on 41
        assertEquals(NavMapAction.TAKE to NavMapShown.OPENING, look(onOld, ourStale = setOf(41)).pair())
        assertEquals(NavMapAction.TAKE to NavMapShown.OPENING, look(onOld, ourDisplay = null, ourStale = setOf(41)).pair())
        // nothing holds it, another app in front: onto the current display (it draws), never over that app
        assertEquals(NavMapAction.TAKE to NavMapShown.OPENING, look(onOld, active = false, ourStale = setOf(41)).pair())
        assertEquals(NavMapAction.NONE to NavMapShown.FAILED, look(onOld, active = false, mayTry = false, ourStale = setOf(41)).pair())
        // …the desktop in front: back to the main screen
        assertEquals(
            NavMapAction.GIVE_BACK to NavMapShown.OPENING,
            look(onOld, active = false, ourStale = setOf(41), desktop = true).pair(),
        )
        // a display that is not ours is the cluster's (or another app's): shown as such, never touched
        assertEquals(NavMapAction.NONE to NavMapShown.ON_CLUSTER, look(onOld).pair())
        // while the projection runs nothing is moved, even from our old display
        assertEquals(NavMapAction.NONE to NavMapShown.ON_CLUSTER, look(onOld, projection = true, ourStale = setOf(41)).pair())
    }

    // car test 2026-12-09: the HUD lost the arrows with the map in the tile — a display without a surface is off and
    // Android puts the navigator on it to sleep (no picture, no voice, no guidance to read)
    @Test fun theTilesDisplayIsNeverLeftWithoutASurface() {
        assertEquals(NavSurface.TILE, NavMap.surfaceFor(tileVisible = true))
        assertEquals(NavSurface.SINK, NavMap.surfaceFor(tileVisible = false))
    }

    // review 2026-12-10: right after a process start (no last look) «always» must not pause
    @Test fun anUnknownLastLookNeverPausesAlways() {
        val d = look(task = onMain, prev = null, active = false, always = true)
        assertFalse(d.paused)
        assertEquals(NavMapAction.TAKE, d.action)
        // a last look that saw it stopped, or on our display, still means the driver opened it himself
        assertTrue(look(task = onMain, prev = notRunning, active = false, always = true).paused)
        assertTrue(look(task = onMain, prev = onOurs, active = false, always = true).paused)
    }

    // car 2026-12-10: two «BYDMateNavTile» displays, one left by an earlier run; the app cannot see the helper's
    // private displays itself, so the helper's list is read
    @Test fun everyOtherDisplayUnderOurNameIsStale() {
        val names = mapOf(0 to "Built-in Screen", 4 to "shared_fission_bg_XDJAScreenProjection_1", 7 to NavMap.VD_NAME, 8 to NavMap.VD_NAME)
        assertEquals(setOf(7), NavMap.staleOurs(names, mine = setOf(8)))
        assertEquals(setOf(7, 8), NavMap.staleOurs(names, mine = emptySet()))
        assertEquals(emptySet<Int>(), NavMap.staleOurs(mapOf(0 to "Built-in Screen"), mine = emptySet()))
    }

    @Test fun thePublicDisplayIsTriedInSeveralFormsBeforeThePrivateOne() {
        // PUBLIC (1) always with OWN_CONTENT_ONLY (8): without it Android adds AUTO_MIRROR, which needs
        // CAPTURE_VIDEO_OUTPUT (car: PUBLIC refused). Touch (64), presentation (2), then the private one last.
        assertEquals(listOf(73, 75, 9, 66), NavMap.DISPLAY_FLAG_TRIES)
        assertTrue(NavMap.DISPLAY_FLAG_TRIES.dropLast(1).all { it and 1 == 1 && it and 8 == 8 })
        assertEquals(0, NavMap.DISPLAY_FLAG_TRIES.last() and 1) // the fallback is private
        assertEquals(0, NavMap.DISPLAY_FLAG_TRIES.last() and 256) // never DESTROY_CONTENT_ON_REMOVAL
    }

    // A size the tile has only for a moment (the car's top bar hidden after the cameras, car 2026-12-11) must not cost a
    // new display and a move of the navigator: with a live display a new size waits until it holds.
    @Test fun aNewSizeWaitsWhileTheDisplayIsLive() {
        assertEquals(NavSizeChange.SAME, NavMap.sizeChange(hasTexture = true, curW = 1236, curH = 964, w = 1236, h = 964, displayLive = true))
        assertEquals(NavSizeChange.SETTLE, NavMap.sizeChange(hasTexture = true, curW = 1236, curH = 964, w = 1236, h = 1076, displayLive = true))
        assertEquals(NavSizeChange.NOW, NavMap.sizeChange(hasTexture = true, curW = 1236, curH = 964, w = 1236, h = 1076, displayLive = false))
    }

    @Test fun noTextureYetIsMadeAtOnce() {
        // the size known from an earlier run (prefs) but no texture in this process yet
        assertEquals(NavSizeChange.NOW, NavMap.sizeChange(hasTexture = false, curW = 1236, curH = 964, w = 1236, h = 964, displayLive = false))
        assertEquals(NavSizeChange.NOW, NavMap.sizeChange(hasTexture = false, curW = 0, curH = 0, w = 1236, h = 964, displayLive = true))
        assertTrue(NavMap.SIZE_SETTLE_MS in 300L..2_000L)
    }
}
