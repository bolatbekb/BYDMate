package com.bydmate.bricks

/** What the navigator's map tile shows. */
enum class NavMapShown { LIVE, NOT_RUNNING, OPENING, ON_CLUSTER, IN_SPLIT, FAILED }

/** What the tile's session does now: nothing, take the navigator onto its display, or give it back to the main screen. */
enum class NavMapAction { NONE, TAKE, GIVE_BACK }

/**
 * Where the navigator's task is: [taskId] ≤ 0 — not running; [windowingMode] as Android's; [displayId] 0 = the main
 * screen; [left]…[bottom] — the task's bounds on that display (0 when not known), logged with each take.
 */
data class NavTask(
    val taskId: Int,
    val windowingMode: Int,
    val displayId: Int,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
) {
    val running: Boolean get() = taskId > 0
}

/**
 * One look at the world (spec 2026-12-08, stage 2):
 * [tileInLayout] — a map tile is on some page; [bydmateActive] — BYDMate's window is on screen (any tab; leaving it
 * counts only after [NavMap.STOP_GRACE_MS] with the screen on); [always] — the tile's «Всегда забирать»;
 * [paused] — the driver opened the navigator himself while BYDMate was away, so «always» waits for BYDMate;
 * [tileVisible] — the live tile is on screen; [projectionActive] — the cluster projection runs; [task] / [prevTask] —
 * where the navigator is now and was at the last look (null: the helper did not answer); [prevProjection] — the
 * projection ran at the last look; [ourDisplay] — the tile's virtual display; [autoLaunch] — the tile may start the
 * navigator; [launchAsked] — «Открыть навигатор» / «Повторить» pressed; [mayTry] — the retry pacing allows a take;
 * [busy] — a take is under way; [ourStale] — our own older displays still alive (a new size made a new display, or a
 * release failed): the navigator on one of them is ours to take back or give back, never «on the cluster»;
 * [desktop] — the car's desktop has been in front for [NavMap.DESKTOP_MS] ([NavMap.desktopHeld]): the only time a
 * navigator no longer held goes back to the main screen (a move there puts it on top, over whatever app is in front).
 */
data class NavHoldInput(
    val tileInLayout: Boolean,
    val bydmateActive: Boolean,
    val always: Boolean,
    val paused: Boolean,
    val tileVisible: Boolean,
    val projectionActive: Boolean,
    val task: NavTask?,
    val prevTask: NavTask?,
    val prevProjection: Boolean,
    val ourDisplay: Int?,
    val autoLaunch: Boolean = false,
    val launchAsked: Boolean = false,
    val mayTry: Boolean = true,
    val busy: Boolean = false,
    val ourStale: Set<Int> = emptySet(),
    val desktop: Boolean = false,
)

/** Where the tile's display draws: the tile's own picture, or a small drained sink while the tile is off screen. */
enum class NavSurface { TILE, SINK }

/** What a new size of the tile does to the picture ([NavMap.sizeChange]). */
enum class NavSizeChange { SAME, NOW, SETTLE }

/** The decision: [action], what the tile shows, and the «always» pause after it. */
data class NavHoldDecision(val action: NavMapAction, val shown: NavMapShown, val paused: Boolean)

/**
 * The navigator's map tile: pure decisions. The tile holds the navigator while a map tile is in the layout and either
 * BYDMate is on screen or the tile's «Всегда забирать» is on; it never takes it from the cluster projection or a split,
 * an explicit open by the driver wins (pauses «always» until BYDMate comes back), and a failed take is retried at a
 * pace ([mayTry]) — never in a tight loop.
 */
@Suppress("TooManyFunctions") // the tile's pure rules, one small function each, each tested
object NavMap {
    /** Our virtual display's name: a stale one is released only by this name, never the cluster's. */
    const val VD_NAME = "BYDMateNavTile"

    /** BYDMate stopped this long (and the screen on) → it has really left. */
    const val STOP_GRACE_MS = 1500L

    /** The desktop in front this long (owner 2026-12-13: 2 s) → a navigator no longer held goes back to the main screen. */
    const val DESKTOP_MS = 2000L

    /** The tile's settings in [BrickSettings.extra]: may it start the navigator itself; does it always hold it («1»). */
    const val KEY_AUTO = "auto"
    const val KEY_ALWAYS = "always"

    /**
     * The tile's app (owner 2026-12-24): its package; "" — not chosen yet (the tile shows the app grid); absent — a tile
     * from before, which shows the navigator chosen for the cluster ([appOf]).
     */
    const val KEY_APP = "app"

    /** A failed take is tried again after this long, at most [MAX_FAILURES] times, then only on a press or a new appearance. */
    const val RETRY_MS = 10_000L
    const val MAX_FAILURES = 3

    private val SPLIT_MODES = setOf(3, 4, 5, 6)

    @Suppress("CyclomaticComplexMethod", "ReturnCount") // one flat table of the rules, each tested
    fun decide(i: NavHoldInput): NavHoldDecision {
        val t = i.task
        // BYDMate on screen ends the pause of «always»
        var paused = i.paused && !i.bydmateActive
        fun d(a: NavMapAction, s: NavMapShown) = NavHoldDecision(a, s, paused)
        if (i.busy) return d(NavMapAction.NONE, NavMapShown.OPENING)
        if (t == null) return d(NavMapAction.NONE, NavMapShown.FAILED)
        val onOurs = t.running && i.ourDisplay != null && t.displayId == i.ourDisplay
        val onMain = t.running && t.displayId == 0
        // the driver opened it himself while BYDMate was away: it came to the main screen from ours or from nowhere,
        // not back from the cluster
        if (i.always && !i.bydmateActive && !paused && onMain && !i.prevProjection && !i.projectionActive &&
            t.windowingMode !in SPLIT_MODES
        ) {
            // a null last look is unknown (the first look, or the helper did not answer), never «the driver opened it»
            val prev = i.prevTask
            if (prev != null && (!prev.running || (i.ourDisplay != null && prev.displayId == i.ourDisplay))) paused = true
        }
        val hold = i.tileInLayout && !i.projectionActive && (i.bydmateActive || (i.always && !paused))
        val onStale = t.running && t.displayId != 0 && !onOurs && t.displayId in i.ourStale
        // owner 2026-12-13: a move to the main screen puts the navigator on top, so only over the desktop (without
        // «always»), or when the tile is gone (that happens inside BYDMate) — never over another app the driver opened
        val mayGiveBack = !i.tileInLayout || (!i.always && i.desktop)
        return when {
            onOurs -> if (hold || i.projectionActive || !mayGiveBack) {
                d(NavMapAction.NONE, NavMapShown.LIVE)
            } else {
                d(NavMapAction.GIVE_BACK, NavMapShown.OPENING)
            }
            i.projectionActive -> d(NavMapAction.NONE, NavMapShown.ON_CLUSTER)
            // our own older display (car test 2026-12-09: it read as «на приборке»): take it to the current one or give it back
            onStale -> when {
                !hold && mayGiveBack -> d(NavMapAction.GIVE_BACK, NavMapShown.OPENING)
                // not held, another app in front: onto the current display, which draws (the old one may not)
                i.mayTry || i.launchAsked -> d(NavMapAction.TAKE, NavMapShown.OPENING)
                else -> d(NavMapAction.NONE, NavMapShown.FAILED)
            }
            t.running && t.displayId != 0 -> d(NavMapAction.NONE, NavMapShown.ON_CLUSTER)
            t.running && t.windowingMode in SPLIT_MODES -> d(NavMapAction.NONE, NavMapShown.IN_SPLIT)
            t.running -> when {
                !hold -> d(NavMapAction.NONE, NavMapShown.OPENING)
                i.mayTry || i.launchAsked -> d(NavMapAction.TAKE, NavMapShown.OPENING)
                else -> d(NavMapAction.NONE, NavMapShown.FAILED)
            }
            // not running: started only for the tile on screen, by its setting or a press
            hold && i.tileVisible && (i.launchAsked || (i.autoLaunch && i.mayTry)) -> d(NavMapAction.TAKE, NavMapShown.OPENING)
            hold && i.tileVisible && i.autoLaunch -> d(NavMapAction.NONE, NavMapShown.FAILED)
            else -> d(NavMapAction.NONE, NavMapShown.NOT_RUNNING)
        }
    }

    /**
     * Where the display draws: the tile's picture while it is on screen, else the sink — never no surface. A virtual
     * display without a surface is off, and Android puts the apps on it to sleep: the navigator held in a hidden tile
     * stopped (car test 2026-12-09: no HUD arrows, no picture after BYDMate left with «Всегда забирать»).
     */
    fun surfaceFor(tileVisible: Boolean): NavSurface = if (tileVisible) NavSurface.TILE else NavSurface.SINK

    /** How long a new tile size must hold before a live display is made again at it ([sizeChange]). */
    const val SIZE_SETTLE_MS = 800L

    /**
     * A new tile size [w]×[h] against the texture's [curW]×[curH]: the same — nothing; no texture yet, or no live display
     * — a new texture now; a live display — wait until the size holds ([SIZE_SETTLE_MS]). A size the tile has only for
     * a moment (the car's top bar hidden after the cameras, car 2026-12-11) then costs no new display and no move of the
     * navigator.
     */
    @Suppress("LongParameterList") // the texture's size, the new size, the display: one decision
    fun sizeChange(hasTexture: Boolean, curW: Int, curH: Int, w: Int, h: Int, displayLive: Boolean): NavSizeChange = when {
        !hasTexture -> NavSizeChange.NOW
        w == curW && h == curH -> NavSizeChange.SAME
        displayLive -> NavSizeChange.SETTLE
        else -> NavSizeChange.NOW
    }

    /** Whether [pkg], the app in front, is one of the car's desktops [homes] (none known: never). */
    fun isDesktop(pkg: String?, homes: Set<String>): Boolean = pkg != null && pkg in homes

    /** The desktop has been in front since [sinceMs] (null: it is not) for at least [DESKTOP_MS] at [nowMs]. */
    fun desktopHeld(sinceMs: Long?, nowMs: Long): Boolean = sinceMs != null && nowMs - sinceMs >= DESKTOP_MS

    /** May a take be tried now: none failed yet, or the last failure is [RETRY_MS] old and fewer than [MAX_FAILURES]. */
    fun mayTry(failures: Int, lastFailMs: Long, nowMs: Long): Boolean =
        failures == 0 || (failures < MAX_FAILURES && nowMs - lastFailMs >= RETRY_MS)

    /** At most this many app tiles are live at once (owner 2026-12-24: each is a virtual display on the head unit). */
    const val MAX_LIVE = 2

    /** The live app tiles: the first [MAX_LIVE] of the layout; every other copy shows a still placeholder. */
    fun liveBricks(layout: BrickLayout): List<BrickInstance> =
        layout.pages.asSequence().flatMap { it.bricks.asSequence() }.filter { it.typeId == BrickTypes.NAV_MAP }.take(MAX_LIVE).toList()

    fun liveBrickIds(layout: BrickLayout): Set<String> = liveBricks(layout).mapTo(LinkedHashSet()) { it.id }

    /** How many app tiles the layout has (the catalog refuses one more than [MAX_LIVE]). */
    fun count(layout: BrickLayout): Int = layout.pages.sumOf { p -> p.bricks.count { it.typeId == BrickTypes.NAV_MAP } }

    /** BYDMate has left: stopped [stoppedMs] with the screen on. With the screen off (the car asleep) it has not. */
    fun hasLeft(stoppedMs: Long, interactive: Boolean): Boolean = interactive && stoppedMs >= STOP_GRACE_MS

    /**
     * The virtual display's flags, tried in this order (car 2026-12-10: a private display hides the navigator from
     * accessibility, so the HUD gets no maneuvers). PUBLIC (1) always goes with OWN_CONTENT_ONLY (8): without it
     * Android adds AUTO_MIRROR, which needs CAPTURE_VIDEO_OUTPUT, and refuses the shell (the car's refusals of 67/323).
     * PUBLIC|OWN_CONTENT_ONLY with SUPPORTS_TOUCH (64), then with PRESENTATION (2) too, then bare, then the private one
     * (PRESENTATION|SUPPORTS_TOUCH). Never DESTROY_CONTENT_ON_REMOVAL.
     */
    val DISPLAY_FLAG_TRIES: List<Int> = listOf(73, 75, 9, 66)

    /** Every display under our name but [mine] ([displayNames]: the helper's list, id → name): left by an earlier run. */
    fun staleOurs(displayNames: Map<Int, String>, mine: Set<Int>): Set<Int> =
        displayNames.filter { (id, name) -> name == VD_NAME && id !in mine }.keys

    /** The display a past process left behind, if it still exists under our name ([displayNames]: id → name). */
    fun staleToRelease(storedId: Int?, displayNames: Map<Int, String>): Int? =
        storedId?.takeIf { it > 0 && displayNames[it] == VD_NAME }
}

/**
 * The app a tile shows ([NavMap.KEY_APP]): its package; the cluster's [navigator] for a tile from before the choice
 * existed; null — none chosen yet.
 */
fun appTileApp(extra: Map<String, String>, navigator: String): String? = when (val app = extra[NavMap.KEY_APP]) {
    null -> navigator
    "" -> null
    else -> app
}

/** The settings of a new app tile: no app yet, and the two choices made before it is placed. */
fun newAppTileExtra(giveBack: Boolean, autoStart: Boolean): Map<String, String> = mapOf(
    NavMap.KEY_APP to "",
    NavMap.KEY_ALWAYS to if (giveBack) "0" else "1",
    NavMap.KEY_AUTO to if (autoStart) "1" else "0",
)

/** Whether the tile may start the navigator itself (its settings' extra). */
fun navMapAuto(extra: Map<String, String>): Boolean = extra[NavMap.KEY_AUTO] == "1"

/** Whether the tile always holds the navigator, even with BYDMate away (its settings' extra). */
fun navMapAlways(extra: Map<String, String>): Boolean = extra[NavMap.KEY_ALWAYS] == "1"
