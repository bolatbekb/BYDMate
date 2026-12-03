package com.bydmate.app.fork.widget

import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.mutableStateOf
import java.lang.ref.WeakReference
import kotlin.math.ceil

private const val TAG = "SantaHatWindow"

/**
 * The hat's size and how far it sticks out of the widget card, as pure arithmetic (unit-tested).
 *
 * The hat is drawn in a square box of [HAT_BOX_DP] (scaled by the widget size) split into 100×100
 * units. Its fur band centre — unit point ([PIVOT_X], [PIVOT_Y]) — sits [CORNER_INSET_UNITS] inside
 * the card's top-left corner along both axes, so the band (tilted [TILT_DEG]) covers the card's rounded
 * corner and its border: it runs a little over the top edge and a little down the left edge. Around
 * the band centre the tilted hat reaches 57.3 units left and 54.1 units up (sampled numerically), so
 * it sticks out of the card by those minus the inset; [OVERFLOW_LEFT_UNITS] / [OVERFLOW_TOP_UNITS]
 * round that up for antialiasing.
 */
object SantaHatInsets {
    /** Hat box side at widget scale 1.0; the tilted hat itself is ≈ 0.78 of it tall (≈ 45 dp). */
    const val HAT_BOX_DP = 58f
    const val PIVOT_X = 56f
    const val PIVOT_Y = 72f
    const val TILT_DEG = -33f
    const val CORNER_INSET_UNITS = 10f
    const val OVERFLOW_LEFT_UNITS = 49f
    const val OVERFLOW_TOP_UNITS = 46f

    private fun usable(v: Float): Boolean = v > 0f && !v.isInfinite()

    /** Hat box side in px for widget [scale] at screen [density]. */
    fun boxPx(scale: Float, density: Float): Float = HAT_BOX_DP * scale * density

    /**
     * Extra window space the hat needs on the left (first) and on the top (second), in px.
     * Zero when the hat is not [visible] or the inputs are not usable.
     */
    fun overflowPx(scale: Float, density: Float, visible: Boolean): Pair<Int, Int> {
        if (!visible || !usable(scale) || !usable(density)) return 0 to 0
        val unit = boxPx(scale, density) / 100f
        return ceil(OVERFLOW_LEFT_UNITS * unit).toInt() to ceil(OVERFLOW_TOP_UNITS * unit).toInt()
    }
}

/** Where the hat goes in the widget window: [dx]/[dy] = margin left/top of the card, [boxPx] = hat box side. */
data class HatGeometry(val dx: Int = 0, val dy: Int = 0, val boxPx: Float = 0f) {
    val visible: Boolean get() = dx > 0 && dy > 0 && boxPx > 0f
}

/**
 * The hat's place in the floating widget window. The widget controller asks [decide] when it builds
 * the window (hat on + December → margin, otherwise zero = the window exactly as before) and
 * [rescale] when the widget size changes; the decision holds for the window's lifetime. Every step
 * is guarded: any failure means no hat and zero margin.
 */
object SantaHatWindow {
    /** Read by [WithSantaHat]; zero geometry = no hat, no padding. */
    val geometry = mutableStateOf(HatGeometry())

    @Volatile private var shown = false
    private var buttonLayer: WeakReference<View>? = null

    val dx: Int get() = geometry.value.dx
    val dy: Int get() = geometry.value.dy

    /** Decides for a new window whether the hat is shown and returns its geometry (zero when not). */
    fun decide(context: Context, scale: Float, density: Float): HatGeometry {
        shown = runCatching {
            santaHatVisible(SantaHatPrefs.isEnabled(context), currentMonth())
        }.getOrDefault(false)
        buttonLayer = null
        return rescale(scale, density)
    }

    /** Recomputes the geometry for a new widget [scale], keeping the window's decision. */
    fun rescale(scale: Float, density: Float): HatGeometry {
        val g = runCatching {
            val (dx, dy) = SantaHatInsets.overflowPx(scale, density, shown)
            HatGeometry(dx, dy, if (dx > 0) SantaHatInsets.boxPx(scale, density) else 0f)
        }.onFailure { Log.w(TAG, "geometry failed: ${it.message}") }.getOrDefault(HatGeometry())
        geometry.value = g
        applyButtonMargins()
        return g
    }

    /**
     * Shifts the widget's button layer (a sibling of the panel in the window) by the hat margin, so
     * the buttons stay under the card. Remembered weakly so [rescale] can move it again.
     */
    fun attachButtonLayer(view: View) {
        buttonLayer = WeakReference(view)
        applyButtonMargins()
    }

    private fun applyButtonMargins() {
        runCatching {
            val view = buttonLayer?.get() ?: return
            val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
            val g = geometry.value
            if (lp.leftMargin == g.dx && lp.topMargin == g.dy) return
            lp.leftMargin = g.dx
            lp.topMargin = g.dy
            view.layoutParams = lp
        }.onFailure { Log.w(TAG, "button margins failed: ${it.message}") }
    }
}
