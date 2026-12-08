package com.bydmate.app.fork.navtile

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.os.PowerManager
import android.util.Log
import android.view.Surface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.bydmate.bricks.BrickLayout
import com.bydmate.bricks.NavMap
import com.bydmate.bricks.NavMapAction
import com.bydmate.bricks.NavMapInput
import com.bydmate.bricks.NavMapShown
import com.bydmate.bricks.NavTask
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.lang.ref.WeakReference

/**
 * fork: the navigator's map tile's session (trial, spec 2026-12-08), one per process. It owns the picture's
 * [SurfaceTexture] (kept across page swipes: the tile's TextureView only borrows it), the virtual display drawn into
 * it, and the moves of the navigator's task: taken once when the tile appears ([NavMap.decide]), given back to the
 * main screen when the live tile leaves the layout or BYDMate leaves for another app. Everything runs on the main
 * thread under one lock; the helper's commands go to IO in [NavTileAuthor].
 */
@Suppress("TooManyFunctions") // the tile's lifecycle hooks, one small function each
object NavTileSession {
    private const val TAG = "NavTile"
    private const val PREFS = "bydmate_navtile"
    private const val KEY_VD = "vd_id"
    private const val POLL_MS = 2_000L

    /** The first look waits this long: the tile's size settles (the status line comes) before a display is made. */
    private const val SETTLE_MS = 700L
    private const val STARTUP_TRIES = 6
    private const val STARTUP_RETRY_MS = 5_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private var author: NavTileAuthor? = null

    private val _state = MutableStateFlow(NavMapShown.NOT_RUNNING)
    val state: StateFlow<NavMapShown> = _state.asStateFlow()

    private var texture: SurfaceTexture? = null
    private var surface: Surface? = null
    private var width = 0
    private var height = 0
    private var displayId: Int? = null
    private var visible = false
    private var autoLaunch = false
    private var tried = false
    private var busy = false
    private var displayTried = false
    private var staleRead = false
    private var staleId: Int? = null
    private var pollJob: Job? = null
    private var stopJob: Job? = null

    private fun author(context: Context): NavTileAuthor = author ?: AuthorNavTile(context).also { author = it }

    // ---- the picture (main thread, from the tile's TextureView) ----

    /** The texture the tile shows, kept from an earlier TextureView; null before the first one. */
    fun keptTexture(): SurfaceTexture? = texture

    /** A TextureView's texture is ready at [w]×[h]: keep it; a new texture or size re-makes the display. */
    fun adopt(context: Context, st: SurfaceTexture, w: Int, h: Int) {
        if (st === texture && w == width && h == height) return
        val old = displayId
        if (st !== texture) {
            surface?.release()
            texture = st
            surface = Surface(st)
        }
        width = w
        height = h
        displayId = null
        if (old != null) {
            tried = false // the navigator goes back to the main screen with the old display: take it again
            displayTried = false
            scope.launch { lock.withLock { release(context, old) } }
        }
        Log.i(TAG, "texture ${w}x$h")
    }

    /** Whether [st] is ours: the TextureView then must not release it when it goes. */
    fun keeps(st: SurfaceTexture): Boolean = st === texture

    // ---- the tile on screen ----

    /** The live tile is on screen: take the navigator once (if it may), then watch where it is. */
    fun onVisible(context: Context, auto: Boolean) {
        visible = true
        autoLaunch = auto
        watch(context, launch = auto)
    }

    /**
     * One appearance (or one press): a fresh single take, then a look every [POLL_MS] while the tile is on screen.
     * After a failure (no display, the helper silent, the take refused) the looking stops — no retries by itself;
     * the next appearance or «Повторить» starts again.
     */
    private fun watch(context: Context, launch: Boolean) {
        tried = false
        displayTried = false
        pollJob?.cancel()
        pollJob = scope.launch {
            delay(SETTLE_MS)
            while (isActive && visible) {
                lock.withLock { tick(context, launch) }
                if (_state.value == NavMapShown.FAILED) break
                delay(POLL_MS)
            }
        }
    }

    /** The tile left the screen (another page, tab, the editor): nothing moves, the watching stops. */
    fun onHidden() {
        visible = false
        pollJob?.cancel()
        pollJob = null
    }

    /** «Открыть навигатор» / «Повторить»: one more take, starting the navigator if it is not running. */
    fun open(context: Context) {
        if (visible) watch(context, launch = true)
    }

    // ---- the layout and BYDMate ----

    /**
     * At process start: if a killed process left the navigator on our display, give it back now — not only when the
     * home is opened. The helper may come up a little later, so a failed release is tried again a few times.
     */
    fun startup(context: Context) {
        val app = context.applicationContext
        scope.launch {
            repeat(STARTUP_TRIES) {
                if (lock.withLock { cleanup(app) }) return@launch
                delay(STARTUP_RETRY_MS)
            }
        }
    }

    /** The saved layout changed: without a live map tile the navigator goes back and the display is released. */
    fun onLayout(context: Context, saved: BrickLayout) {
        scope.launch {
            lock.withLock {
                cleanup(context)
                if (NavMap.liveBrickId(saved) == null) dropAll(context)
            }
        }
    }

    private var watched: WeakReference<LifecycleOwner>? = null

    /**
     * Watches BYDMate's own window ([owner] = the activity, not the home's screen: switching tabs must not count as
     * leaving), once per activity; the watch outlives the home, so leaving BYDMate from any tab gives the navigator back.
     */
    fun attach(owner: LifecycleOwner, context: Context) {
        if (watched?.get() === owner) return
        watched = WeakReference(owner)
        val app = context.applicationContext
        owner.lifecycle.addObserver(object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                when (event) {
                    Lifecycle.Event.ON_STOP -> onActivityStop(app)
                    Lifecycle.Event.ON_START -> onActivityStart()
                    Lifecycle.Event.ON_DESTROY -> source.lifecycle.removeObserver(this)
                    else -> Unit
                }
            }
        })
    }

    /** BYDMate stopped: if after a short grace it is still away with the screen on, give the navigator back. */
    fun onActivityStop(context: Context) {
        stopJob?.cancel()
        stopJob = scope.launch {
            delay(NavMap.STOP_GRACE_MS)
            lock.withLock {
                val ours = displayId ?: return@withLock
                val a = author(context)
                val task = a.task(a.navigatorPackage())
                val onOurs = task != null && task.running && task.displayId == ours
                if (NavMap.returnOnStop(NavMap.STOP_GRACE_MS, interactive(context), onOurs) && task != null) {
                    Log.i(TAG, "BYDMate left: navigator back to the main screen")
                    a.giveBack(task.taskId)
                }
            }
        }
    }

    /** BYDMate is back before the grace ran out: nothing to give back. */
    fun onActivityStart() {
        stopJob?.cancel()
        stopJob = null
    }

    // ---- inside the lock ----

    private suspend fun tick(context: Context, launch: Boolean) {
        cleanup(context)
        val a = author(context)
        val pkg = a.navigatorPackage()
        if (visible && displayId == null && !displayTried) {
            displayTried = true // one display per appearance: a refusal is not retried by itself
            ensureDisplay(context, a)
        }
        val task = a.task(pkg)
        val input = NavMapInput(visible, a.projectionActive(), task, displayId, launch, tried, busy)
        val (action, shown) = NavMap.decide(input)
        _state.value = shown
        if (action != NavMapAction.TAKE) return
        val vd = displayId
        tried = true
        if (vd == null) {
            _state.value = NavMapShown.FAILED
            return
        }
        busy = true
        val ok = runCatching { a.take(pkg, vd, width, height) }.getOrDefault(false)
        busy = false
        val after = a.task(pkg)
        _state.value = if (ok && after.on(vd)) NavMapShown.LIVE else NavMapShown.FAILED
        Log.i(TAG, "take $pkg → display $vd: ok=$ok task=$after")
    }

    private suspend fun ensureDisplay(context: Context, a: NavTileAuthor) {
        val s = surface ?: return
        if (width <= 0 || height <= 0) return
        val density = context.resources.displayMetrics.densityDpi
        val id = runCatching { a.createDisplay(width, height, density, s) }.getOrNull() ?: run {
            Log.w(TAG, "virtual display refused")
            return
        }
        displayId = id
        prefs(context).edit().putInt(KEY_VD, id).apply()
        Log.i(TAG, "virtual display $id ${width}x$height@$density")
    }

    /** The navigator back to the main screen if it is on our display, then the display released. */
    private suspend fun dropAll(context: Context) {
        val vd = displayId ?: return
        val a = author(context)
        val task = a.task(a.navigatorPackage())
        if (task.on(vd) && task != null) a.giveBack(task.taskId)
        release(context, vd)
        _state.value = NavMapShown.NOT_RUNNING
    }

    private suspend fun release(context: Context, id: Int) {
        runCatching { author(context).releaseDisplay(id) }
        if (displayId == id) displayId = null
        prefs(context).edit().remove(KEY_VD).apply()
        Log.i(TAG, "virtual display $id released")
    }

    /**
     * A display a killed process left the navigator on (only ours, by name; the id is read once, before this process
     * makes its own) is released — the system then moves the navigator back to the main screen. True when nothing is
     * left to clean; false while the release failed (the helper not up yet), for [startup] to try again.
     */
    private suspend fun cleanup(context: Context): Boolean {
        if (!staleRead) {
            staleRead = true
            staleId = prefs(context).getInt(KEY_VD, -1).takeIf { it > 0 }
            prefs(context).edit().remove(KEY_VD).apply()
        }
        val id = staleId ?: return true
        val dm = context.getSystemService(DisplayManager::class.java)
        val names = dm?.displays.orEmpty().associate { it.displayId to it.name }
        if (NavMap.staleToRelease(id, names) == null) {
            staleId = null // gone already, or not ours: never touch it
            return true
        }
        val ok = runCatching { author(context).releaseDisplay(id) }.getOrDefault(false)
        if (ok) staleId = null
        Log.i(TAG, "stale virtual display $id from an earlier run: released=$ok")
        return ok
    }

    private fun NavTask?.on(vd: Int): Boolean = this != null && running && displayId == vd

    private fun interactive(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isInteractive ?: true

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
