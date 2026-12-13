package com.bydmate.app.fork.navtile

import com.bydmate.bricks.NavTask

/** The helper's commands [giveBackCore] uses, one each, so the order is tested without a car. */
internal class GiveBackOps(
    /** The task to the main screen (display 0). */
    val move: suspend (taskId: Int) -> Boolean,
    /** The navigator's task as it is now (null: the helper did not answer). */
    val state: suspend () -> NavTask?,
    /** The task fullscreen. On DiLink 5 the helper re-applies mode and display with one `am start` (same task) and,
     *  only if that is not confirmed, removes and relaunches it — a new task id (the cluster's pull-back reads it too). */
    val fullscreen: suspend (taskId: Int) -> Boolean,
    /** No bounds left from the tile's display. */
    val clearBounds: suspend (taskId: Int) -> Boolean,
)

/**
 * The navigator from the tile's display back to the main screen. Moved first: on the tile's display it is fullscreen
 * already, so the helper's fullscreen — on DiLink 5 a launch, at worst a relaunch — runs only when the move left it in a
 * window (a Leopard 8 showed it half-screen and shifted up after a bare move, 2026-12-12). Bounds go to the task that is
 * there after that, a relaunched one by its new id. Done only when it stands fullscreen on the main screen.
 */
internal suspend fun giveBackCore(taskId: Int, ops: GiveBackOps): Boolean {
    if (!ops.move(taskId)) return false
    var now = ops.state()
    if (now != null && now.taskId == taskId && now.windowingMode != WINDOWING_MODE_FULLSCREEN) {
        ops.fullscreen(taskId)
        now = ops.state()
    }
    ops.clearBounds(now?.takeIf { it.running }?.taskId ?: taskId)
    return now != null && now.running && now.displayId == 0 && now.windowingMode == WINDOWING_MODE_FULLSCREEN
}

/** ActivityTaskManager's fullscreen windowing mode. */
internal const val WINDOWING_MODE_FULLSCREEN = 1
