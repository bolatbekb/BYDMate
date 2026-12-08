package com.bydmate.bricks

/** What the navigator's map tile shows. */
enum class NavMapShown { LIVE, NOT_RUNNING, OPENING, ON_CLUSTER, IN_SPLIT, FAILED }

/** What the tile's session does now: nothing, or take the navigator onto its own display. */
enum class NavMapAction { NONE, TAKE }

/** Where the navigator's task is: [taskId] ≤ 0 — not running; [windowingMode] as Android's; [displayId] 0 = the main screen. */
data class NavTask(val taskId: Int, val windowingMode: Int, val displayId: Int) {
    val running: Boolean get() = taskId > 0
}

/**
 * One look at the world: [visible] — the tile is on screen (BYDMate shown, its page open, not editing);
 * [projectionActive] — the cluster projection runs; [task] — where the navigator is (null: the helper did not
 * answer); [ourDisplay] — the tile's virtual display, null while it has none; [autoLaunch] — the tile may start
 * the navigator itself; [tried] — one take was already made since the tile appeared (or the button was pressed);
 * [busy] — a take is under way.
 */
data class NavMapInput(
    val visible: Boolean,
    val projectionActive: Boolean,
    val task: NavTask?,
    val ourDisplay: Int?,
    val autoLaunch: Boolean,
    val tried: Boolean,
    val busy: Boolean,
)

/**
 * The navigator's map tile (trial, spec 2026-12-08): pure decisions. The tile takes the navigator once, when it
 * appears, and only from the main screen in full screen; it never fights the cluster projection or a split, never
 * retries by itself, and gives the navigator back to the main screen when it goes away.
 */
object NavMap {
    /** Our virtual display's name: a stale one is released only by this name, never the cluster's. */
    const val VD_NAME = "BYDMateNavTile"

    /** BYDMate stopped this long (and the screen on) → it has really left: give the navigator back. */
    const val STOP_GRACE_MS = 1500L

    /** The tile's setting in [BrickSettings.extra]: may it start the navigator itself («1»). Off by default. */
    const val KEY_AUTO = "auto"

    private val SPLIT_MODES = setOf(3, 4, 5, 6)

    fun decide(i: NavMapInput): Pair<NavMapAction, NavMapShown> {
        val t = i.task
        return when {
            i.busy -> NavMapAction.NONE to NavMapShown.OPENING
            t == null -> NavMapAction.NONE to NavMapShown.FAILED
            t.running && i.ourDisplay != null && t.displayId == i.ourDisplay -> NavMapAction.NONE to NavMapShown.LIVE
            i.projectionActive -> NavMapAction.NONE to NavMapShown.ON_CLUSTER
            t.running && t.displayId != 0 -> NavMapAction.NONE to NavMapShown.ON_CLUSTER
            t.running && t.windowingMode in SPLIT_MODES -> NavMapAction.NONE to NavMapShown.IN_SPLIT
            !i.visible -> NavMapAction.NONE to (if (t.running) NavMapShown.OPENING else NavMapShown.NOT_RUNNING)
            i.tried -> NavMapAction.NONE to (if (t.running || i.autoLaunch) NavMapShown.FAILED else NavMapShown.NOT_RUNNING)
            t.running || i.autoLaunch -> NavMapAction.TAKE to NavMapShown.OPENING
            else -> NavMapAction.NONE to NavMapShown.NOT_RUNNING
        }
    }

    /** The one live map: the first navigator's map tile of the layout; every other copy shows a still placeholder. */
    fun liveBrickId(layout: BrickLayout): String? =
        layout.pages.asSequence().flatMap { it.bricks.asSequence() }.firstOrNull { it.typeId == BrickTypes.NAV_MAP }?.id

    /** BYDMate has left (stopped [stoppedMs] with the screen on) while the navigator is on our display: give it back. */
    fun returnOnStop(stoppedMs: Long, interactive: Boolean, onOurDisplay: Boolean): Boolean =
        onOurDisplay && interactive && stoppedMs >= STOP_GRACE_MS

    /** The display a past process left behind, if it still exists under our name ([displayNames]: id → name). */
    fun staleToRelease(storedId: Int?, displayNames: Map<Int, String>): Int? =
        storedId?.takeIf { it > 0 && displayNames[it] == VD_NAME }
}

/** Whether the tile may start the navigator itself (its settings' extra). */
fun navMapAuto(extra: Map<String, String>): Boolean = extra[NavMap.KEY_AUTO] == "1"
