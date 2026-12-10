package com.bydmate.app.fork.navtile

import android.content.Context
import android.view.MotionEvent
import android.view.Surface
import com.bydmate.app.cluster.ClusterEntryPoint
import com.bydmate.app.cluster.ClusterProjectionManager
import com.bydmate.app.cluster.NAVI_PACKAGE
import com.bydmate.bricks.NavMap
import com.bydmate.bricks.NavTask
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * fork: the navigator's map tile's one door to the author's code — the helper's display and task commands, the
 * cluster projection's state and the navigator chosen for it. Nothing here moves anything on its own.
 */
internal interface NavTileAuthor {
    /** The navigator chosen in BYDMate (the cluster projection's app). */
    fun navigatorPackage(): String
    fun projectionActive(): Boolean
    suspend fun task(pkg: String): NavTask?
    suspend fun createDisplay(width: Int, height: Int, density: Int, surface: Surface): Int?
    suspend fun releaseDisplay(id: Int): Boolean
    suspend fun take(pkg: String, displayId: Int, width: Int, height: Int): Boolean
    suspend fun giveBack(taskId: Int): Boolean
    /** The display's surface; null pauses the picture (the navigator keeps running, draws nothing). */
    suspend fun setSurface(displayId: Int, surface: Surface?): Boolean
    /** One touch into the display, one-way (call off the main thread). */
    fun touch(displayId: Int, event: MotionEvent): Boolean
}

internal class AuthorNavTile(context: Context) : NavTileAuthor {
    private val app = context.applicationContext
    private val helper by lazy { EntryPointAccessors.fromApplication(app, ClusterEntryPoint::class.java).helperClient() }

    override fun navigatorPackage(): String =
        app.getSharedPreferences(ClusterProjectionManager.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(ClusterProjectionManager.KEY_TARGET_PACKAGE, NAVI_PACKAGE)?.takeIf { it.isNotBlank() } ?: NAVI_PACKAGE

    override fun projectionActive(): Boolean = ClusterProjectionManager.isProjectionActive()

    override suspend fun task(pkg: String): NavTask? = io {
        helper.getTaskState(pkg)?.let { NavTask(it.taskId, it.windowingMode, it.displayId) }
    }

    /** The cluster's flags: TRUSTED | OWN_CONTENT_ONLY | PRESENTATION, first with PUBLIC, then without. */
    override suspend fun createDisplay(width: Int, height: Int, density: Int, surface: Surface): Int? = io {
        helper.createVirtualDisplay(NavMap.VD_NAME, width, height, density, VD_FLAGS or VD_PUBLIC, surface)
            ?: helper.createVirtualDisplay(NavMap.VD_NAME, width, height, density, VD_FLAGS, surface)
    }

    override suspend fun releaseDisplay(id: Int): Boolean = io { helper.releaseVirtualDisplay(id) }

    override suspend fun take(pkg: String, displayId: Int, width: Int, height: Int): Boolean =
        io { helper.launchAndForce(pkg, displayId, width, height) }

    override suspend fun giveBack(taskId: Int): Boolean = io { helper.moveTaskToDisplay(taskId, 0) }

    override suspend fun setSurface(displayId: Int, surface: Surface?): Boolean = io { helper.navTileSetSurface(displayId, surface) }

    override fun touch(displayId: Int, event: MotionEvent): Boolean = helper.navTileTouch(displayId, event)

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    private companion object {
        /**
         * SUPPORTS_TOUCH (64) | PRESENTATION (2). Not the cluster's 322: that adds DESTROY_CONTENT_ON_REMOVAL (256), and a
         * display removed with it closes the navigator on it; without it Android moves the navigator back to the main
         * screen (review 2026-12-10: the app dying, a stale display, a new tile size).
         */
        const val VD_FLAGS = 66
        const val VD_PUBLIC = 1
    }
}
