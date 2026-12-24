package com.bydmate.app.fork.navtile

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.MotionEvent
import android.view.Surface
import com.bydmate.bricks.NavHoldInput
import com.bydmate.bricks.NavMap
import com.bydmate.bricks.NavMapAction
import com.bydmate.bricks.NavMapShown
import com.bydmate.bricks.NavSizeChange
import com.bydmate.bricks.NavSurface
import com.bydmate.bricks.NavTask
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/**
 * fork: one live app tile (owner 2026-12-24: any app, up to [NavMap.MAX_LIVE] tiles at once) — its app [pkg], the
 * picture's [SurfaceTexture] (the tile's TextureView only borrows it), the virtual display drawn into it and the app's
 * moves, decided by [NavMap.decide]. The cluster rules count only when [pkg] is the navigator chosen for the cluster.
 * What every tile shares — BYDMate's windows, the desktop clock, the lock, the helper — is [NavTileSession]'s. Its
 * suspend functions run inside the session's lock.
 */
@Suppress("TooManyFunctions") // the tile's lifecycle hooks, one small function each
class AppTileSlot internal constructor(
    val brickId: String,
    val pkg: String,
    private val host: NavTileSession,
) {
    internal var always = false
    internal var autoLaunch = false

    private val _state = MutableStateFlow(NavMapShown.NOT_RUNNING)
    val state: StateFlow<NavMapShown> = _state.asStateFlow()

    // the picture
    private var texture: SurfaceTexture? = null
    private var surface: Surface? = null
    internal var width = 0
    internal var height = 0
    @Volatile internal var displayId: Int? = null

    // a new tile size waits until it holds while a display is live ([NavMap.sizeChange])
    private var wantW = 0
    private var wantH = 0
    private var resizeJob: Job? = null

    /** The live tile's view: told when a size that held gives the picture a new texture. */
    var onNewTexture: ((SurfaceTexture) -> Unit)? = null

    // frames the tile's texture got since the last look ([checkFrames]): none while live and on screen = a black tile
    @Volatile private var frames = 0
    private var framesJob: Job? = null

    /** Every display this tile made and has not seen released: an older one still holding the app is ours. */
    internal val ourDisplays = mutableSetOf<Int>()

    // the sink a hidden tile's display draws into; made on first use, drained on its own thread
    private var sinkThread: HandlerThread? = null
    private var sink: ImageReader? = null

    internal var tileVisible = false
    private var paused = false
    private var prevTask: NavTask? = null
    private var prevProjection = false
    private var launchAsked = false
    private var failures = 0
    private var lastFailMs = 0L
    private var busy = false

    // ---- the picture (main thread, from the tile's TextureView) ----

    /** The texture the tile shows at [w]×[h]: the same across page swipes; a new size as [NavMap.sizeChange] says. */
    fun texture(context: Context, w: Int, h: Int): SurfaceTexture {
        wantW = w
        wantH = h
        val t = texture
        return when (NavMap.sizeChange(t != null, width, height, w, h, displayId != null)) {
            NavSizeChange.SAME -> {
                resizeJob?.cancel()
                t ?: newTexture(context, w, h)
            }
            NavSizeChange.SETTLE -> {
                if (resizeJob?.isActive != true) log("tile ${w}x$h: the display stays ${width}x$height until it holds")
                resizeJob?.cancel()
                resizeJob = host.scope.launch {
                    delay(NavMap.SIZE_SETTLE_MS)
                    if (wantW == width && wantH == height) return@launch
                    val nt = newTexture(context, wantW, wantH)
                    onNewTexture?.invoke(nt)
                }
                t ?: newTexture(context, w, h)
            }
            NavSizeChange.NOW -> newTexture(context, w, h)
        }
    }

    /** A new texture at [w]×[h]; a display made at the old size goes, the next look makes one at this size. */
    private fun newTexture(context: Context, w: Int, h: Int): SurfaceTexture {
        val nt = SurfaceTexture(false).apply { setDefaultBufferSize(w, h) }
        val old = displayId
        texture = nt
        surface?.release()
        surface = Surface(nt)
        width = w
        height = h
        host.persist(context)
        if (old != null) {
            displayId = null // a new size: a new display; the old one goes, the app is taken again
            host.scope.launch { host.lock.withLock { release(context, old) } }
        }
        log("texture ${w}x$h")
        return nt
    }

    /** Whether [st] is ours: the TextureView must not release it when it goes. */
    fun keeps(st: SurfaceTexture): Boolean = st === texture

    /** The live tile is on screen: the picture runs, a fresh round of takes may start. */
    fun onVisible(context: Context) {
        tileVisible = true
        failures = 0
        host.scope.launch {
            host.lock.withLock { displayId?.let { vd -> setSurfaceLogged(context, vd, NavSurface.TILE, "visible") } }
        }
        checkFrames(context, "visible")
        host.kick()
    }

    /** The tile left the screen: the display draws into the sink (the app keeps running awake), nothing moves. */
    fun onHidden(context: Context) {
        tileVisible = false
        framesJob?.cancel()
        host.scope.launch {
            host.lock.withLock { displayId?.let { vd -> setSurfaceLogged(context, vd, NavMap.surfaceFor(tileVisible), "hidden") } }
        }
    }

    private suspend fun setSurfaceLogged(context: Context, vd: Int, target: NavSurface, why: String) {
        val s = if (target == NavSurface.TILE) surface else sinkSurface()
        val ok = runCatching { host.author(context).setSurface(vd, s) }.getOrDefault(false)
        log("surface → ${target.name.lowercase()} on display $vd ($why): ok=$ok")
    }

    /** A frame came into the tile's texture (its TextureView's update). */
    fun onFrame() {
        frames++
    }

    /** A few seconds after the tile came on screen or the app was taken: no frames while live = set the surface again. */
    private fun checkFrames(context: Context, why: String) {
        framesJob?.cancel()
        framesJob = host.scope.launch {
            frames = 0
            delay(FRAMES_CHECK_MS)
            val n = frames
            val vd = displayId
            log("tile frames in ${FRAMES_CHECK_MS / 1000} s ($why): $n, display $vd ${width}x$height, ${_state.value}")
            val liveOnScreen = tileVisible && _state.value == NavMapShown.LIVE
            if (n == 0 && vd != null && liveOnScreen) {
                host.lock.withLock { if (displayId == vd) setSurfaceLogged(context, vd, NavSurface.TILE, "no frames") }
            }
        }
    }

    private fun pictureSurface(): Surface? = when (NavMap.surfaceFor(tileVisible)) {
        NavSurface.TILE -> surface
        NavSurface.SINK -> sinkSurface()
    }

    /** The sink's surface: a tiny ImageReader whose every frame is dropped at once, so the app never waits. */
    private fun sinkSurface(): Surface? {
        sink?.let { return it.surface }
        return runCatching {
            val thread = HandlerThread("AppTileSink").apply { start() }
            val reader = ImageReader.newInstance(SINK_W, SINK_H, PixelFormat.RGBA_8888, 2)
            reader.setOnImageAvailableListener({ r -> runCatching { r.acquireLatestImage()?.close() } }, Handler(thread.looper))
            sinkThread = thread
            sink = reader
            reader.surface
        }.onFailure { Log.w(TAG, "sink: ${it.message}") }.getOrNull()
    }

    private fun closeSink() {
        runCatching { sink?.close() }
        sink = null
        sinkThread?.quitSafely()
        sinkThread = null
    }

    /** «Открыть» / «Повторить». */
    fun open() {
        launchAsked = true
        failures = 0
        host.kick()
    }

    /** A touch on the live tile, in the tile's pixels (= the display's): copied and sent one-way. */
    fun touch(event: MotionEvent) {
        if (displayId == null || _state.value != NavMapShown.LIVE) return
        host.sendTouch(this, MotionEvent.obtain(event))
    }

    // ---- inside the lock ----

    internal suspend fun tick(context: Context, held: Boolean) {
        val a = host.author(context)
        val navigator = pkg == a.navigatorPackage()
        val task = a.task(pkg)
        // the cluster's rules are the cluster navigator's only
        val projection = navigator && a.projectionActive()
        val now = System.currentTimeMillis()
        val d = NavMap.decide(
            NavHoldInput(
                held, host.bydmateActive, always, paused, tileVisible, projection, task, prevTask, prevProjection,
                displayId, autoLaunch, launchAsked, NavMap.mayTry(failures, lastFailMs, now), busy,
                ourDisplays.filterTo(HashSet()) { it != displayId }, host.desktopHeld(now),
            ),
        )
        if (d.paused != paused) log(if (d.paused) "opened by the driver: «always» waits for BYDMate" else "pause over")
        paused = d.paused
        prevTask = task
        prevProjection = projection
        _state.value = d.shown
        when (d.action) {
            NavMapAction.NONE -> Unit
            NavMapAction.GIVE_BACK -> if (task != null) {
                val ok = runCatching { a.giveBack(pkg, task.taskId) }.getOrDefault(false)
                log("back to the main screen: ok=$ok (desktop held: ${host.desktopHeld(now)}, held: $held)")
            }
            NavMapAction.TAKE -> take(context, a)
        }
    }

    private suspend fun take(context: Context, a: NavTileAuthor) {
        launchAsked = false
        ensureDisplay(context, a)
        val vd = displayId
        if (vd == null) {
            fail()
            return
        }
        busy = true
        _state.value = NavMapShown.OPENING
        val ok = runCatching { a.take(pkg, vd, width, height) }.getOrDefault(false)
        busy = false
        val after = runCatching { a.task(pkg) }.getOrNull()
        prevTask = after
        val placed = after?.let { it.running && it.displayId == vd } == true
        if (ok && placed) {
            failures = 0
            _state.value = NavMapShown.LIVE
            if (!tileVisible) runCatching { a.setSurface(vd, pictureSurface()) } else checkFrames(context, "take")
            ourDisplays.filter { it != vd }.forEach { old -> release(context, old) }
        } else {
            fail()
        }
        log("take → display $vd: ok=$ok task=$after failures=$failures")
    }

    private fun fail() {
        failures++
        lastFailMs = System.currentTimeMillis()
        _state.value = NavMapShown.FAILED
    }

    private suspend fun ensureDisplay(context: Context, a: NavTileAuthor) {
        if (displayId != null) return
        if (width <= 0 || height <= 0) return // the tile was never on screen: its size is unknown yet
        if (texture == null) texture(context, width, height)
        val s = surface ?: return
        val density = context.resources.displayMetrics.densityDpi
        val id = runCatching { a.createDisplay(width, height, density, s) }.getOrNull() ?: run {
            Log.w(TAG, "[$pkg] virtual display refused")
            return
        }
        displayId = id
        ourDisplays += id
        log("virtual display $id ${width}x$height@$density")
    }

    /** The app back to the main screen from every display of this tile, each released; the picture let go. */
    internal suspend fun dropAll(context: Context) {
        val ids = (ourDisplays + listOfNotNull(displayId)).toSet()
        ids.forEach { release(context, it) }
        _state.value = NavMapShown.NOT_RUNNING
    }

    /** Forget the picture: the tile is gone or shows another app (after [dropAll]). */
    internal fun dispose() {
        resizeJob?.cancel()
        framesJob?.cancel()
        onNewTexture = null
        surface?.release()
        surface = null
        texture?.release()
        texture = null
        closeSink()
    }

    private suspend fun release(context: Context, id: Int) {
        host.giveBackFrom(context, id, listOf(pkg))
        val ok = runCatching { host.author(context).releaseDisplay(id) }.getOrDefault(false)
        // a display that would not go stays known: the app left on it is still ours, never «on the cluster»
        if (ok) ourDisplays -= id
        if (displayId == id) displayId = null
        if (ourDisplays.isEmpty()) closeSink()
        log("virtual display $id released=$ok")
    }

    private fun log(msg: String) = Log.i(TAG, "[$pkg] $msg")

    private companion object {
        const val TAG = "NavTile"
        const val FRAMES_CHECK_MS = 3_000L
        const val SINK_W = 64
        const val SINK_H = 36
    }
}
