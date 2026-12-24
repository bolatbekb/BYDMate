package com.bydmate.app.fork.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.bydmate.app.ui.home.NowPlayingSource
import com.bydmate.app.ui.overlay.OverlayLifecycleOwner
import com.bydmate.app.ui.theme.BYDMateOverlayTheme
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

/** The «Панель плеера» switch of the floating widget (off by default, owner 2026-12-24). */
object WidgetMusicPanelPrefs {
    private const val PREFS = "bydmate_widget_music"
    private const val KEY_ON = "enabled"
    private val on = MutableStateFlow<Boolean?>(null)

    fun enabled(context: Context): StateFlow<Boolean?> {
        if (on.value == null) on.value = prefs(context).getBoolean(KEY_ON, false)
        return on.asStateFlow()
    }

    fun isEnabled(context: Context): Boolean = enabled(context).value == true

    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ON, value).apply()
        on.value = value
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/**
 * fork: the player panel beside the floating widget (owner 2026-12-21 mockup, 2026-12-24 order): a window of its own,
 * the widget card's size, on the side with the room ([MusicPanelPlacement]). It follows the card — position and
 * visibility read off the card's view every [FOLLOW_MS] — so the author's controller only hands the card over
 * ([follow]) and says when the widget goes ([stop]). Shown only with the switch on, the card on screen and a track
 * known; while it may show, it keeps the media-session poll running (the home stops it when it leaves).
 */
@SuppressLint("StaticFieldLeak") // the application context and the overlay views, released in hide()/stop()
object WidgetMusicPanel {
    private const val TAG = "WidgetMusic"
    private const val FOLLOW_MS = 250L
    private const val ATTACH_WAITS = 20

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loop: Job? = null
    private var window: ComposeView? = null
    private var lifecycle: OverlayLifecycleOwner? = null
    private var params: WindowManager.LayoutParams? = null
    private val side = mutableStateOf(MusicPanelSide.RIGHT)
    private val scale = mutableStateOf(1f)

    /** The widget is on screen with [card] — its card view: follow it. A new card replaces the old one. */
    fun follow(context: Context, card: View) {
        val app = context.applicationContext
        loop?.cancel()
        loop = scope.launch {
            // the card is handed over right after addView: it is attached on the next frame
            var waits = ATTACH_WAITS
            while (isActive && !card.isAttachedToWindow && waits-- > 0) delay(FOLLOW_MS)
            while (isActive) {
                if (!card.isAttachedToWindow) break
                tick(app, card)
                delay(FOLLOW_MS)
            }
            NowPlayingSource.releasePanel()
            hide(app)
        }
    }

    /** The widget went away. */
    fun stop(context: Context) {
        loop?.cancel()
        loop = null
        NowPlayingSource.releasePanel()
        hide(context.applicationContext)
    }

    private fun tick(app: Context, card: View) {
        val enabled = WidgetMusicPanelPrefs.isEnabled(app)
        val cardShown = card.isShown && card.width > 0 && card.height > 0
        if (enabled && cardShown) NowPlayingSource.holdForPanel(app, scope) else NowPlayingSource.releasePanel()
        if (!enabled || !cardShown || !NowPlayingSource.state.value.hasTrack) {
            hide(app)
            return
        }
        val at = IntArray(2).also { card.getLocationOnScreen(it) }
        val metrics = app.resources.displayMetrics
        // the card's view carries the new-year hat's margin at its top-left: the card itself is inside it
        val dx = SantaHatWindow.dx
        val dy = SantaHatWindow.dy
        val w = card.width - dx
        val h = card.height - dy
        val spot = MusicPanelPlacement.spot(at[0] + dx, at[1] + dy, w, h, metrics.widthPixels, metrics.heightPixels)
        side.value = spot.side
        scale.value = h / (MusicPanelSize.HEIGHT_DP * metrics.density)
        show(app, spot, w, h)
    }

    private fun show(app: Context, spot: MusicPanelSpot, w: Int, h: Int) {
        val wm = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val p = params
        val view = window
        if (view != null && p != null) {
            val moved = p.x != spot.x || p.y != spot.y
            val resized = p.width != w || p.height != h
            if (!moved && !resized) return
            p.x = spot.x
            p.y = spot.y
            p.width = w
            p.height = h
            runCatching { wm.updateViewLayout(view, p) }.onFailure { Log.w(TAG, "move: ${it.message}") }
            return
        }
        val owner = OverlayLifecycleOwner().also { it.onCreate() }
        val compose = ComposeView(app).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                BYDMateOverlayTheme(context = app, applyFontScale = false) {
                    MusicPanelView(side.value, scale.value)
                }
            }
        }
        val lp = WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = spot.x
            y = spot.y
        }
        val added = runCatching { wm.addView(compose, lp) }.onFailure { Log.w(TAG, "add: ${it.message}") }.isSuccess
        if (!added) {
            owner.onDestroy()
            return
        }
        window = compose
        lifecycle = owner
        params = lp
        Log.i(TAG, "panel shown (${spot.side})")
    }

    private fun hide(app: Context) {
        val view = window ?: return
        val wm = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { wm.removeView(view) }
        lifecycle?.onDestroy()
        window = null
        lifecycle = null
        params = null
        Log.i(TAG, "panel hidden")
    }
}
