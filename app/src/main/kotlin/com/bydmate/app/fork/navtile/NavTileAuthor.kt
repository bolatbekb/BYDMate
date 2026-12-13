package com.bydmate.app.fork.navtile

import android.content.Context
import android.util.Log
import android.view.MotionEvent
import android.view.Surface
import com.bydmate.app.cluster.ClusterEntryPoint
import com.bydmate.app.cluster.ClusterProjectionManager
import com.bydmate.app.cluster.NAVI_PACKAGE
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.widget.WidgetController
import com.bydmate.bricks.NavMap
import com.bydmate.bricks.NavTask
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * fork: the navigator's map tile's one door to the author's code — the helper's display and task commands, the
 * cluster projection's state and the navigator chosen for it. Nothing here moves anything on its own.
 */
@Suppress("TooManyFunctions") // one function per author API the session uses, like its implementation
internal interface NavTileAuthor {
    /** The navigator chosen in BYDMate (the cluster projection's app). */
    fun navigatorPackage(): String
    fun projectionActive(): Boolean

    /** The app in front on the main screen, as the floating widget reads it (null: not known). */
    fun foregroundPackage(): StateFlow<String?>

    /** The car's desktops (the system's HOME apps), as the widget's «only on the desktop» reads them. */
    fun homePackages(): Set<String>
    suspend fun task(pkg: String): NavTask?
    suspend fun createDisplay(width: Int, height: Int, density: Int, surface: Surface): Int?
    suspend fun releaseDisplay(id: Int): Boolean

    /** Every display the helper sees, id → name (the app cannot see the helper's private ones); null: no answer. */
    suspend fun displayNames(): Map<Int, String>?
    suspend fun take(pkg: String, displayId: Int, width: Int, height: Int): Boolean
    suspend fun giveBack(taskId: Int): Boolean
    /** The display's surface; null pauses the picture (the navigator keeps running, draws nothing). */
    suspend fun setSurface(displayId: Int, surface: Surface?): Boolean
    /** One touch into the display, one-way (call off the main thread). */
    fun touch(displayId: Int, event: MotionEvent): Boolean
}

@Suppress("TooManyFunctions") // the thin adapter: one function per author API the session uses
internal class AuthorNavTile(context: Context) : NavTileAuthor {
    private val app = context.applicationContext
    private val helper by lazy { EntryPointAccessors.fromApplication(app, ClusterEntryPoint::class.java).helperClient() }

    override fun navigatorPackage(): String =
        app.getSharedPreferences(ClusterProjectionManager.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(ClusterProjectionManager.KEY_TARGET_PACKAGE, NAVI_PACKAGE)?.takeIf { it.isNotBlank() } ?: NAVI_PACKAGE

    override fun projectionActive(): Boolean = ClusterProjectionManager.isProjectionActive()

    override fun foregroundPackage(): StateFlow<String?> = TrackingService.foregroundPackage

    /** Read once found (empty is asked again): the same query as the widget's, without BYDMate itself. */
    override fun homePackages(): Set<String> =
        homes ?: WidgetController.queryHomePackages(app).also { if (it.isNotEmpty()) homes = it }

    @Volatile private var homes: Set<String>? = null

    override suspend fun task(pkg: String): NavTask? = io {
        helper.getTaskState(pkg)?.let { NavTask(it.taskId, it.windowingMode, it.displayId, it.left, it.top, it.right, it.bottom) }
    }

    /** The flags of [NavMap.DISPLAY_FLAG_TRIES] in turn, the first the system accepts; which one is logged. */
    override suspend fun createDisplay(width: Int, height: Int, density: Int, surface: Surface): Int? = io {
        for (flags in NavMap.DISPLAY_FLAG_TRIES) {
            val id = helper.createVirtualDisplay(NavMap.VD_NAME, width, height, density, flags, surface)
            if (id != null) {
                Log.i(TAG, "virtual display flags=$flags accepted (${if (flags and VD_PUBLIC != 0) "public" else "private"})")
                return@io id
            }
        }
        null
    }

    override suspend fun displayNames(): Map<Int, String>? = io { helper.listDisplays()?.associate { it.id to it.name } }

    override suspend fun releaseDisplay(id: Int): Boolean = io { helper.releaseVirtualDisplay(id) }

    override suspend fun take(pkg: String, displayId: Int, width: Int, height: Int): Boolean =
        io { helper.launchAndForce(pkg, displayId, width, height) }

    /**
     * The navigator to the main screen, as the cluster projection pulls it back: moved, then fullscreen if it is not, and
     * no bounds left from our display (a Leopard 8 showed it half-screen and shifted up after a bare move, 2026-12-12).
     */
    override suspend fun giveBack(taskId: Int): Boolean = io {
        val moved = helper.moveTaskToDisplay(taskId, 0)
        if (moved) {
            val state = helper.getTaskState(navigatorPackage())
            if (state != null && state.taskId == taskId && state.windowingMode != WINDOWING_MODE_FULLSCREEN) {
                helper.setTaskWindowingMode(taskId, WINDOWING_MODE_FULLSCREEN)
            }
            helper.setTaskBounds(taskId, 0, 0, 0, 0)
        }
        moved
    }

    override suspend fun setSurface(displayId: Int, surface: Surface?): Boolean = io { helper.navTileSetSurface(displayId, surface) }

    override fun touch(displayId: Int, event: MotionEvent): Boolean = helper.navTileTouch(displayId, event)

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    private companion object {
        const val TAG = "NavTile"
        const val VD_PUBLIC = 1
    }
}

/** ActivityTaskManager's fullscreen windowing mode. */
private const val WINDOWING_MODE_FULLSCREEN = 1
