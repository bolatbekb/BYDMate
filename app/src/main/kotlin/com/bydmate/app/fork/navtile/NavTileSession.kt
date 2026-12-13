package com.bydmate.app.fork.navtile

import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.media.ImageReader
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.util.Log
import android.view.MotionEvent
import android.view.Surface
import com.bydmate.bricks.BrickLayout
import com.bydmate.bricks.NavHoldInput
import com.bydmate.bricks.NavMap
import com.bydmate.bricks.NavMapAction
import com.bydmate.bricks.NavMapShown
import com.bydmate.bricks.NavSizeChange
import com.bydmate.bricks.NavSurface
import com.bydmate.bricks.NavTask
import com.bydmate.bricks.navMapAlways
import com.bydmate.bricks.navMapAuto
import com.bydmate.app.ui.home.HomeStyle
import com.bydmate.app.ui.home.HomeStyleState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * fork: the navigator's map tile's session (spec 2026-12-08, stages 1–2), one per process. It owns the picture's
 * [SurfaceTexture] (the tile's TextureView only borrows it), the virtual display drawn into it, and the navigator's
 * moves, decided by [NavMap.decide]: held while a map tile is in the layout and BYDMate is on screen (any tab) — or
 * always, with the tile's «Всегда забирать» — never against the cluster or a split. No longer held, it goes back to the main
 * screen only once the car's desktop has been in front for 2 s (a move there puts it on top: never over another app the
 * driver went to, owner 2026-12-13); until then it stays on its display, drawing, the HUD and the voice going on.
 * While the tile is away the display draws into a small drained sink instead of the tile — never into nothing: a display
 * without a surface is off and Android puts the navigator on it to sleep (car test 2026-12-09: the HUD lost its arrows
 * and the voice went quiet with «Всегда забирать»). Touches on the
 * live tile go to the display one-way. Everything runs on the main thread under one lock; helper calls go to IO.
 */
@Suppress("TooManyFunctions", "LargeClass") // the tile's lifecycle hooks, one small function each
object NavTileSession {
    private const val TAG = "NavTile"
    private const val PREFS = "bydmate_navtile"
    private const val KEY_VD = "vd_id"
    private const val KEY_TILE = "tile"
    private const val KEY_ALWAYS = "always"
    private const val KEY_AUTO = "auto"
    private const val KEY_W = "w"
    private const val KEY_H = "h"
    private const val POLL_ACTIVE_MS = 2_000L
    private const val POLL_AWAY_MS = 4_000L
    private const val STARTUP_TRIES = 6
    private const val STARTUP_RETRY_MS = 5_000L

    /** While BYDMate is stopped with the screen off: how often to look whether it woke with another app in front. */
    private const val SCREEN_OFF_RECHECK_MS = 5_000L

    /** How long after the tile came on screen or the navigator was taken the frames that reached it are counted. */
    private const val FRAMES_CHECK_MS = 3_000L

    /** The sink's size: the navigator keeps drawing at its display's size, the sink takes a tiny scaled copy. */
    private const val SINK_W = 64
    private const val SINK_H = 36

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private var author: NavTileAuthor? = null
    private var app: Context? = null

    private val _state = MutableStateFlow(NavMapShown.NOT_RUNNING)
    val state: StateFlow<NavMapShown> = _state.asStateFlow()

    // the picture
    private var texture: SurfaceTexture? = null
    private var surface: Surface? = null
    private var width = 0
    private var height = 0
    @Volatile private var displayId: Int? = null

    // a new tile size waits until it holds while a display is live ([NavMap.sizeChange])
    private var wantW = 0
    private var wantH = 0
    private var resizeJob: Job? = null

    /** The live tile's view: told when a size that held gives the picture a new texture. */
    var onNewTexture: ((SurfaceTexture) -> Unit)? = null

    // frames the tile's texture got since the last look ([checkFrames]): none while live and on screen = a black tile
    @Volatile private var frames = 0
    private var framesJob: Job? = null

    /** Every display this process made and has not seen released: an older one still holding the navigator is ours. */
    private val ourDisplays = mutableSetOf<Int>()

    // the sink a hidden tile's display draws into (see the class note); made on first use, drained on its own thread
    private var sinkThread: HandlerThread? = null
    private var sink: ImageReader? = null

    // the world
    private var tileInLayout = false
    private var always = false
    private var autoLaunch = false
    private var tileVisible = false
    private var started = 0
    private var bydmateActive = false

    /** Since when the car's desktop is in front (null: another app is) — the only place a held-no-more navigator goes back. */
    private var desktopSince: Long? = null
    private var desktopJob: Job? = null
    private var paused = false
    private var prevTask: NavTask? = null
    private var prevProjection = false
    private var launchAsked = false
    private var failures = 0
    private var lastFailMs = 0L
    private var busy = false
    private var staleDone = false

    private var loopJob: Job? = null
    private var leaveJob: Job? = null
    private val touches = Channel<MotionEvent>(Channel.UNLIMITED)

    private fun author(context: Context): NavTileAuthor = author ?: AuthorNavTile(context).also { author = it }

    // ---- start ----

    /**
     * At process start: BYDMate's windows are watched (any activity, any tab), a display a killed process left behind
     * is released, the last layout's tile and settings are read back — so «Всегда забирать» works before the home is
     * ever opened — and the touches' one-way lane starts.
     */
    fun startup(context: Context) {
        val a = context.applicationContext
        app = a
        (a as? Application)?.registerActivityLifecycleCallbacks(Windows)
        val p = prefs(a)
        tileInLayout = p.getBoolean(KEY_TILE, false)
        always = p.getBoolean(KEY_ALWAYS, false)
        autoLaunch = p.getBoolean(KEY_AUTO, false)
        width = p.getInt(KEY_W, 0)
        height = p.getInt(KEY_H, 0)
        scope.launch {
            var left = STARTUP_TRIES
            while (left-- > 0 && !lock.withLock { cleanup(a) }) delay(STARTUP_RETRY_MS)
        }
        scope.launch { author(a).foregroundPackage().collect { onForeground(a, it) } }
        scope.launch(Dispatchers.IO) {
            for (ev in touches) {
                val vd = displayId
                if (vd != null) runCatching { author(a).touch(vd, ev) }
                ev.recycle()
            }
        }
        ensureLoop()
    }

    /**
     * The app in front changed (the widget's reading): the desktop starts its clock, another app stops it. Once the
     * desktop has held for [NavMap.DESKTOP_MS] the next look may give the navigator back.
     */
    private fun onForeground(context: Context, pkg: String?) {
        val desktop = NavMap.isDesktop(pkg, author(context).homePackages())
        if (!desktop) {
            desktopSince = null
            desktopJob?.cancel()
            return
        }
        if (desktopSince != null) return
        desktopSince = System.currentTimeMillis()
        desktopJob?.cancel()
        desktopJob = scope.launch {
            delay(NavMap.DESKTOP_MS)
            kick()
        }
    }

    /** BYDMate's own windows: on screen while any is started; away only after the grace, with the screen on. */
    private object Windows : Application.ActivityLifecycleCallbacks {
        override fun onActivityStarted(activity: Activity) {
            started++
            leaveJob?.cancel()
            if (!bydmateActive) {
                bydmateActive = true
                kick()
            }
        }

        override fun onActivityStopped(activity: Activity) {
            started = (started - 1).coerceAtLeast(0)
            if (started > 0) return
            leaveJob?.cancel()
            leaveJob = scope.launch { watchLeave() }
        }

        /**
         * Stopped with the screen on: gone after the grace. Stopped with the screen off (the car asleep): not gone — but
         * if the screen comes back while BYDMate stays stopped (another app in front), gone after one more grace
         * (review 2026-12-10). Ends when BYDMate starts again (the job is cancelled).
         */
        private suspend fun watchLeave() {
            var screenWasOff = false
            var onChecks = 0
            while (true) {
                delay(if (screenWasOff && onChecks == 0) SCREEN_OFF_RECHECK_MS else NavMap.STOP_GRACE_MS)
                val ctx = app ?: return
                if (started > 0) return
                if (!interactive(ctx)) {
                    screenWasOff = true
                    onChecks = 0
                    continue
                }
                onChecks++
                if (!screenWasOff || onChecks >= 2) {
                    bydmateActive = false
                    Log.i(TAG, "BYDMate left")
                    kick()
                    return
                }
            }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    // ---- the layout ----

    /** The saved layout: is there a map tile, and its settings. Without one the navigator goes back home. */
    fun onLayout(context: Context, saved: BrickLayout) {
        val live = NavMap.liveBrick(saved)
        tileInLayout = live != null
        always = live?.let { navMapAlways(it.settings.extra) } ?: false
        autoLaunch = live?.let { navMapAuto(it.settings.extra) } ?: false
        prefs(context).edit().putBoolean(KEY_TILE, tileInLayout).putBoolean(KEY_ALWAYS, always)
            .putBoolean(KEY_AUTO, autoLaunch).apply()
        ensureLoop()
    }

    /** The home style changed: the tile holds only on «Моя панель» (review 2026-12-10). */
    fun onHomeStyle() = ensureLoop()

    /** A map tile in the saved layout and «Моя панель» the home: only then is the navigator held. */
    private fun held(): Boolean = tileInLayout && HomeStyleState.current == HomeStyle.BRICKS

    // ---- the picture (main thread, from the tile's TextureView) ----

    /**
     * The texture the tile shows at [w]×[h]: the same one across page swipes. A new size makes a new one at once when
     * no display is live; with a live display only once the size has held ([NavMap.sizeChange]) — until then the tile
     * shows the current picture.
     */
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
                if (resizeJob?.isActive != true) Log.i(TAG, "tile ${w}x$h: the display stays ${width}x$height until it holds")
                resizeJob?.cancel()
                resizeJob = scope.launch {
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
        prefs(context).edit().putInt(KEY_W, w).putInt(KEY_H, h).apply()
        if (old != null) {
            displayId = null // a new size: a new display; the old one goes, the navigator is taken again
            scope.launch { lock.withLock { release(context, old) } }
        }
        Log.i(TAG, "texture ${w}x$h")
        return nt
    }

    /** Whether [st] is ours: the TextureView must not release it when it goes. */
    fun keeps(st: SurfaceTexture): Boolean = st === texture

    /** The live tile is on screen: the picture runs, a fresh round of takes may start. */
    fun onVisible(context: Context) {
        tileVisible = true
        failures = 0
        scope.launch {
            lock.withLock { displayId?.let { vd -> setSurfaceLogged(context, vd, NavSurface.TILE, "visible") } }
        }
        checkFrames(context, "visible")
        kick()
    }

    /** The tile left the screen: the display draws into the sink (the navigator keeps running awake), nothing moves. */
    fun onHidden(context: Context) {
        tileVisible = false
        framesJob?.cancel()
        scope.launch {
            lock.withLock { displayId?.let { vd -> setSurfaceLogged(context, vd, NavMap.surfaceFor(tileVisible), "hidden") } }
        }
    }

    /** The display draws into [target] now (inside the lock); logged, so a black tile shows where its picture went. */
    private suspend fun setSurfaceLogged(context: Context, vd: Int, target: NavSurface, why: String) {
        val s = if (target == NavSurface.TILE) surface else sinkSurface()
        val ok = runCatching { author(context).setSurface(vd, s) }.getOrDefault(false)
        Log.i(TAG, "surface → ${target.name.lowercase()} on display $vd ($why): ok=$ok")
    }

    /** A frame came into the tile's texture (its TextureView's update). */
    fun onFrame() {
        frames++
    }

    /**
     * A few seconds after the tile came on screen or the navigator was taken: how many frames reached the tile. None
     * while it is live and on screen is the black tile (car 2026-12-11, back from the cameras): the display's surface is
     * set again, once, and that is logged too.
     */
    private fun checkFrames(context: Context, why: String) {
        framesJob?.cancel()
        framesJob = scope.launch {
            frames = 0
            delay(FRAMES_CHECK_MS)
            val n = frames
            val vd = displayId
            Log.i(TAG, "tile frames in ${FRAMES_CHECK_MS / 1000} s ($why): $n, display $vd ${width}x$height, ${_state.value}")
            val liveOnScreen = tileVisible && _state.value == NavMapShown.LIVE
            if (n == 0 && vd != null && liveOnScreen) {
                lock.withLock { if (displayId == vd) setSurfaceLogged(context, vd, NavSurface.TILE, "no frames") }
            }
        }
    }

    /** What the display draws into now ([NavMap.surfaceFor]): the tile's surface, or the sink. */
    private fun pictureSurface(): Surface? = when (NavMap.surfaceFor(tileVisible)) {
        NavSurface.TILE -> surface
        NavSurface.SINK -> sinkSurface()
    }

    /** The sink's surface: a tiny ImageReader whose every frame is dropped at once, so the navigator never waits. */
    private fun sinkSurface(): Surface? {
        sink?.let { return it.surface }
        return runCatching {
            val thread = HandlerThread("NavTileSink").apply { start() }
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

    /** «Открыть навигатор» / «Повторить». */
    fun open() {
        launchAsked = true
        failures = 0
        kick()
    }

    /** A touch on the live tile, in the tile's pixels (= the display's): copied and sent one-way. */
    fun touch(event: MotionEvent) {
        if (displayId == null || _state.value != NavMapShown.LIVE) return
        touches.trySend(MotionEvent.obtain(event))
    }

    // ---- the loop ----

    private fun ensureLoop() {
        if (!held()) {
            loopJob?.cancel()
            loopJob = null
            // nothing holds it: the navigator back home and every display of ours released
            app?.let { ctx -> if (displayId != null || ourDisplays.isNotEmpty()) scope.launch { lock.withLock { dropAll(ctx) } } }
            return
        }
        if (loopJob?.isActive == true) return
        loopJob = scope.launch {
            while (isActive && held()) {
                app?.let { ctx -> lock.withLock { tick(ctx) } }
                delay(if (bydmateActive) POLL_ACTIVE_MS else POLL_AWAY_MS)
            }
        }
    }

    /** One look now (a change of BYDMate's windows, the tile on screen, a press). */
    private fun kick() {
        val ctx = app ?: return
        if (!held()) {
            ensureLoop()
            return
        }
        scope.launch { lock.withLock { tick(ctx) } }
        ensureLoop()
    }

    // ---- inside the lock ----

    @Suppress("LongMethod") // one look: read, decide, act
    private suspend fun tick(context: Context) {
        cleanup(context)
        val a = author(context)
        val pkg = a.navigatorPackage()
        val task = a.task(pkg)
        val projection = a.projectionActive()
        val now = System.currentTimeMillis()
        val d = NavMap.decide(
            NavHoldInput(
                held(), bydmateActive, always, paused, tileVisible, projection, task, prevTask, prevProjection,
                displayId, autoLaunch, launchAsked, NavMap.mayTry(failures, lastFailMs, now), busy,
                ourDisplays.filterTo(HashSet()) { it != displayId }, NavMap.desktopHeld(desktopSince, now),
            ),
        )
        if (d.paused != paused) Log.i(TAG, if (d.paused) "opened by the driver: «always» waits for BYDMate" else "pause over")
        paused = d.paused
        prevTask = task
        prevProjection = projection
        _state.value = d.shown
        when (d.action) {
            NavMapAction.NONE -> Unit
            NavMapAction.GIVE_BACK -> if (task != null) {
                val ok = runCatching { a.giveBack(task.taskId) }.getOrDefault(false)
                Log.i(TAG, "navigator back to the main screen: ok=$ok (desktop in front: ${desktopSince != null}, tile: $tileInLayout)")
            }
            NavMapAction.TAKE -> take(context, a, pkg)
        }
    }

    private suspend fun take(context: Context, a: NavTileAuthor, pkg: String) {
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
            // made or taken while the tile is away: the display draws into the sink, the navigator stays awake
            if (!tileVisible) runCatching { a.setSurface(vd, pictureSurface()) } else checkFrames(context, "take")
            // an older display of ours it was taken from is empty now
            ourDisplays.filter { it != vd }.forEach { old -> release(context, old) }
        } else {
            fail()
        }
        Log.i(TAG, "take $pkg → display $vd: ok=$ok task=$after failures=$failures")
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
            Log.w(TAG, "virtual display refused")
            return
        }
        displayId = id
        ourDisplays += id
        prefs(context).edit().putInt(KEY_VD, id).apply()
        Log.i(TAG, "virtual display $id ${width}x$height@$density")
    }

    /**
     * The navigator back to the main screen from any display of ours, then every one released (review 2026-12-10: an
     * older display whose release failed kept it too).
     */
    private suspend fun dropAll(context: Context) {
        val ids = (ourDisplays + listOfNotNull(displayId)).toSet()
        if (ids.isEmpty()) return
        ids.forEach { release(context, it) }
        _state.value = NavMapShown.NOT_RUNNING
    }

    /** The navigator off display [id] to the main screen, if it is there (a display is released only empty). */
    private suspend fun giveBackFrom(context: Context, id: Int) {
        val a = author(context)
        val task = runCatching { a.task(a.navigatorPackage()) }.getOrNull() ?: return
        if (task.running && task.displayId == id) {
            val ok = runCatching { a.giveBack(task.taskId) }.getOrDefault(false)
            Log.i(TAG, "navigator back to the main screen from display $id: ok=$ok")
        }
    }

    private suspend fun release(context: Context, id: Int) {
        giveBackFrom(context, id)
        val ok = runCatching { author(context).releaseDisplay(id) }.getOrDefault(false)
        // a display that would not go stays known: the navigator left on it is still ours, never «on the cluster»
        if (ok) ourDisplays -= id
        if (displayId == id) displayId = null
        if (displayId == null) prefs(context).edit().remove(KEY_VD).apply()
        if (ourDisplays.isEmpty()) closeSink()
        Log.i(TAG, "virtual display $id released=$ok")
    }

    /**
     * Displays an earlier run left under our name (car 2026-12-10: two «BYDMateNavTile» displays): the navigator on one
     * goes back to the main screen, then each is released. Read from the helper's list — the app cannot see the
     * helper's private displays. True when nothing is left; false while the helper does not answer or a release fails.
     */
    private suspend fun cleanup(context: Context): Boolean {
        if (staleDone) return true
        val names = runCatching { author(context).displayNames() }.getOrNull() ?: return false
        val stale = NavMap.staleOurs(names, ourDisplays + listOfNotNull(displayId))
        var ok = true
        for (id in stale) {
            giveBackFrom(context, id)
            val released = runCatching { author(context).releaseDisplay(id) }.getOrDefault(false)
            // not released: still ours by name — the navigator left on it is taken or given back, not «on the cluster»
            if (!released) {
                ok = false
                ourDisplays += id
            }
            Log.i(TAG, "virtual display $id from an earlier run: released=$released")
        }
        if (ok) {
            staleDone = true
            prefs(context).edit().remove(KEY_VD).apply()
        }
        return ok
    }

    private fun interactive(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isInteractive ?: true

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
