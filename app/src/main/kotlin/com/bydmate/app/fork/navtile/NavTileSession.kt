package com.bydmate.app.fork.navtile

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import android.view.MotionEvent
import com.bydmate.bricks.BrickLayout
import com.bydmate.bricks.NavMap
import com.bydmate.bricks.appTileApp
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
 * fork: the app tiles' session (spec 2026-12-08 navigator map → owner 2026-12-24 any app, up to [NavMap.MAX_LIVE]
 * tiles), one per process. Each live tile with a chosen app is an [AppTileSlot]: its own virtual display, picture and
 * moves. Shared here: BYDMate's windows (on screen while any activity is started; away after the grace with the screen
 * on), the car's desktop clock (a tile's app no longer held goes back to the main screen only once the desktop has
 * been in front for 2 s — a move there puts it on top, owner 2026-12-13), the cleanup of displays an earlier run left,
 * the one lock every look runs under, and the touches' one-way lane. Held only on «Моя панель».
 */
@Suppress("TooManyFunctions") // the tiles' lifecycle hooks, one small function each
object NavTileSession {
    private const val TAG = "NavTile"
    private const val PREFS = "bydmate_navtile"
    private const val KEY_TILES = "tiles"
    private const val POLL_ACTIVE_MS = 2_000L
    private const val POLL_AWAY_MS = 4_000L
    private const val STARTUP_TRIES = 6
    private const val STARTUP_RETRY_MS = 5_000L
    private const val SCREEN_OFF_RECHECK_MS = 5_000L
    private const val FIELD = '\u001F'
    private const val RECORD = '\u001E'

    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    internal val lock = Mutex()
    private var author: NavTileAuthor? = null
    private var app: Context? = null

    private val _slots = MutableStateFlow<Map<String, AppTileSlot>>(emptyMap())

    /** The live tiles with a chosen app, by brick id. */
    val slots: StateFlow<Map<String, AppTileSlot>> = _slots.asStateFlow()

    /** Tiles gone or switched to another app, still giving their app back. */
    private val retiring = mutableSetOf<AppTileSlot>()

    private var started = 0
    @Volatile internal var bydmateActive = false
    private var desktopSince: Long? = null
    private var desktopJob: Job? = null
    private var staleDone = false
    private var loopJob: Job? = null
    private var leaveJob: Job? = null
    private val touches = Channel<Pair<AppTileSlot, MotionEvent>>(Channel.UNLIMITED)

    internal fun author(context: Context): NavTileAuthor = author ?: AuthorNavTile(context).also { author = it }

    // ---- start ----

    /**
     * At process start: BYDMate's windows are watched, the last layout's tiles are read back — so «держать всегда»
     * works before the home is ever opened — displays a killed process left are released, the touches' lane starts.
     */
    fun startup(context: Context) {
        val a = context.applicationContext
        app = a
        (a as? Application)?.registerActivityLifecycleCallbacks(Windows)
        _slots.value = restore(a)
        scope.launch {
            var left = STARTUP_TRIES
            while (left-- > 0 && !lock.withLock { cleanup(a) }) delay(STARTUP_RETRY_MS)
        }
        scope.launch { author(a).foregroundPackage().collect { onForeground(a, it) } }
        scope.launch(Dispatchers.IO) {
            for ((slot, ev) in touches) {
                val vd = slot.displayId
                if (vd != null) runCatching { author(a).touch(vd, ev) }
                ev.recycle()
            }
        }
        ensureLoop()
    }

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

    internal fun desktopHeld(now: Long): Boolean = NavMap.desktopHeld(desktopSince, now)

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

        /** Stopped with the screen on: gone after the grace; stopped asleep: gone only if it wakes with another app. */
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

    /**
     * The saved layout: its live app tiles ([NavMap.liveBricks]) with their apps and settings. A tile gone, or showing
     * another app now, gives its app back and lets its display go.
     */
    fun onLayout(context: Context, saved: BrickLayout) {
        val navigator = author(context).navigatorPackage()
        val old = _slots.value
        val next = LinkedHashMap<String, AppTileSlot>()
        val tiles = NavMap.liveBricks(saved).mapNotNull { b -> appTileApp(b.settings.extra, navigator)?.let { b to it } }
            // one app in one tile only: a second tile with the same app stays still
            .distinctBy { it.second }
        for ((b, pkg) in tiles) {
            val slot = old[b.id]?.takeIf { it.pkg == pkg } ?: AppTileSlot(b.id, pkg, this).also { fresh ->
                // a new app in a known tile: it keeps the tile's size for its first display
                old[b.id]?.let { fresh.width = it.width; fresh.height = it.height }
            }
            slot.always = navMapAlways(b.settings.extra)
            slot.autoLaunch = navMapAuto(b.settings.extra)
            next[b.id] = slot
        }
        val gone = old.values.filter { next[it.brickId] !== it }
        _slots.value = next
        persist(context)
        gone.forEach(::retire)
        ensureLoop()
    }

    /** The home style changed: the tiles hold only on «Моя панель». */
    fun onHomeStyle() = ensureLoop()

    private fun retire(slot: AppTileSlot) {
        val ctx = app ?: return
        retiring += slot
        scope.launch {
            lock.withLock { slot.dropAll(ctx) }
            if (slot.ourDisplays.isEmpty()) retiring -= slot
            slot.dispose()
        }
    }

    private fun onBricks(): Boolean = HomeStyleState.current == HomeStyle.BRICKS

    private fun held(): Boolean = _slots.value.isNotEmpty() && onBricks()

    // ---- the loop ----

    private fun ensureLoop() {
        if (!held()) {
            loopJob?.cancel()
            loopJob = null
            // nothing holds them: every tile's app back home, every display of ours released
            app?.let { ctx ->
                val live = _slots.value.values.filter { it.displayId != null || it.ourDisplays.isNotEmpty() }
                if (live.isNotEmpty()) scope.launch { lock.withLock { live.forEach { it.dropAll(ctx) } } }
            }
            return
        }
        if (loopJob?.isActive == true) return
        loopJob = scope.launch {
            while (isActive && held()) {
                app?.let { ctx -> lock.withLock { tickAll(ctx) } }
                delay(if (bydmateActive) POLL_ACTIVE_MS else POLL_AWAY_MS)
            }
        }
    }

    /** One look now (a change of BYDMate's windows, a tile on screen, a press). */
    internal fun kick() {
        val ctx = app ?: return
        if (!held()) {
            ensureLoop()
            return
        }
        scope.launch { lock.withLock { tickAll(ctx) } }
        ensureLoop()
    }

    private suspend fun tickAll(context: Context) {
        cleanup(context)
        val held = onBricks()
        for (slot in _slots.value.values) slot.tick(context, held)
    }

    internal fun sendTouch(slot: AppTileSlot, ev: MotionEvent) {
        touches.trySend(slot to ev)
    }

    // ---- inside the lock ----

    /** Any of [pkgs] found on display [id] goes back to the main screen (a display is released only empty). */
    internal suspend fun giveBackFrom(context: Context, id: Int, pkgs: Collection<String>) {
        val a = author(context)
        for (pkg in pkgs.toSet()) {
            val task = runCatching { a.task(pkg) }.getOrNull() ?: continue
            if (task.running && task.displayId == id) {
                val ok = runCatching { a.giveBack(pkg, task.taskId) }.getOrDefault(false)
                Log.i(TAG, "[$pkg] back to the main screen from display $id: ok=$ok")
            }
        }
    }

    /**
     * Displays an earlier run left under our name: any app we may have put there (the tiles' apps, the navigator) goes
     * back to the main screen, then each is released. True when nothing is left; false while the helper does not
     * answer or a release fails.
     */
    private suspend fun cleanup(context: Context): Boolean {
        if (staleDone) return true
        val names = runCatching { author(context).displayNames() }.getOrNull() ?: return false
        val mine = (_slots.value.values + retiring).flatMapTo(HashSet()) { it.ourDisplays + listOfNotNull(it.displayId) }
        val stale = NavMap.staleOurs(names, mine)
        val pkgs = _slots.value.values.map { it.pkg } + author(context).navigatorPackage()
        var ok = true
        for (id in stale) {
            giveBackFrom(context, id, pkgs)
            val released = runCatching { author(context).releaseDisplay(id) }.getOrDefault(false)
            if (!released) ok = false
            Log.i(TAG, "virtual display $id from an earlier run: released=$released")
        }
        if (ok) staleDone = true
        return ok
    }

    // ---- what survives the process ----

    /** The live tiles, for the next process start: id, app, «always», «auto», size. */
    internal fun persist(context: Context) {
        val s = _slots.value.values.joinToString(RECORD.toString()) {
            listOf(it.brickId, it.pkg, it.always.flag(), it.autoLaunch.flag(), it.width, it.height).joinToString(FIELD.toString())
        }
        prefs(context).edit().putString(KEY_TILES, s).apply()
    }

    private fun restore(context: Context): Map<String, AppTileSlot> {
        val s = prefs(context).getString(KEY_TILES, null).orEmpty()
        if (s.isEmpty()) return emptyMap()
        return s.split(RECORD).mapNotNull { rec ->
            val f = rec.split(FIELD)
            if (f.size < 6 || f[1].isEmpty()) return@mapNotNull null
            AppTileSlot(f[0], f[1], this).apply {
                always = f[2] == "1"
                autoLaunch = f[3] == "1"
                width = f[4].toIntOrNull() ?: 0
                height = f[5].toIntOrNull() ?: 0
            }
        }.associateBy { it.brickId }
    }

    private fun Boolean.flag() = if (this) "1" else "0"

    private fun interactive(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isInteractive ?: true

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
