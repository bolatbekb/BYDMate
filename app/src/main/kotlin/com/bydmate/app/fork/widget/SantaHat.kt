package com.bydmate.app.fork.widget

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.bydmate.app.ui.theme.SkinState
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

/** The December hat is shown only when the setting is on and the device's month is December (1-based [month]). */
fun santaHatVisible(enabled: Boolean, month: Int): Boolean = enabled && month == DECEMBER

private const val DECEMBER = 12
private const val TAG = "SantaHat"

/** How often the month is re-checked, so the hat leaves on 1 January without a restart. */
private const val MONTH_CHECK_MS = 30 * 60 * 1000L

/** The hat setting: fork prefs file, default on. Every read/write is guarded; a failure means «no hat». */
object SantaHatPrefs {
    const val PREFS = "bydmate_fork_widget"
    const val KEY = "santa_hat"
    private const val DEFAULT = true

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        runCatching { prefs(context).getBoolean(KEY, DEFAULT) }
            .onFailure { Log.w(TAG, "read failed: ${it.message}") }
            .getOrDefault(false)

    fun setEnabled(context: Context, on: Boolean) {
        runCatching { prefs(context).edit().putBoolean(KEY, on).apply() }
            .onFailure { Log.w(TAG, "write failed: ${it.message}") }
    }

    /** Registers [onChange] for this setting; returns the unregister action (a no-op if registering failed). */
    fun observe(context: Context, onChange: (Boolean) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY) onChange(isEnabled(context))
        }
        return runCatching {
            val p = prefs(context)
            p.registerOnSharedPreferenceChangeListener(listener)
            val unregister: () -> Unit = { runCatching { p.unregisterOnSharedPreferenceChangeListener(listener) } }
            unregister
        }.getOrElse { {} }
    }
}

internal fun currentMonth(): Int =
    runCatching { Calendar.getInstance().get(Calendar.MONTH) + 1 }.getOrDefault(0)

/**
 * Draws [content] (the floating widget card) and, when the window was built with the hat
 * ([SantaHatWindow.geometry] non-zero), a big tilted hat whose fur band covers the card's top-left
 * corner, cap and pompom sticking out above and left of the card. The card is padded by the hat
 * margin, which the controller added to the window, so on screen the card stays where it was.
 * Turning the setting off or the month leaving December hides the hat at once (the transparent margin
 * stays until the widget is shown again). The hat has no pointer input and follows the widget's
 * opacity ([alpha], same 0.3..1.0 clamp as the card). With zero geometry this is a bare Box.
 */
@Composable
fun WithSantaHat(alpha: Float, content: @Composable () -> Unit) {
    val geometry = SantaHatWindow.geometry.value
    if (geometry.visible) HatOverCard(geometry, alpha, content) else Box { content() }
}

@Composable
private fun HatOverCard(geometry: HatGeometry, alpha: Float, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(SantaHatPrefs.isEnabled(context)) }
    DisposableEffect(context) {
        val unregister = SantaHatPrefs.observe(context) { enabled = it }
        onDispose { unregister() }
    }
    val month by produceState(initialValue = currentMonth()) {
        while (true) {
            delay(MONTH_CHECK_MS)
            value = currentMonth()
        }
    }
    val density = LocalDensity.current
    Box {
        Box(
            modifier = Modifier.padding(
                start = with(density) { geometry.dx.toDp() },
                top = with(density) { geometry.dy.toDp() },
            ),
        ) { content() }
        if (santaHatVisible(enabled, month)) {
            val palette = SkinState.palette
            val red = palette.socRed
            val fur = palette.textPrimary
            val shade = palette.navyDark
            val unit = geometry.boxPx / 100f
            // The box's pivot point (band centre) lands just inside the card corner (dx, dy), so the
            // fur covers the corner's arc and border.
            val inset = SantaHatInsets.CORNER_INSET_UNITS
            val left = (geometry.dx - (SantaHatInsets.PIVOT_X - inset) * unit).roundToInt()
            val top = (geometry.dy - (SantaHatInsets.PIVOT_Y - inset) * unit).roundToInt()
            Canvas(
                modifier = Modifier
                    .offset { IntOffset(left, top) }
                    .size(with(density) { geometry.boxPx.toDp() })
                    .alpha(alpha.coerceIn(0.3f, 1.0f)),
            ) {
                runCatching { drawSantaHat(red = red, fur = fur, shade = shade) }
                    .onFailure { Log.w(TAG, "draw failed: ${it.message}") }
            }
        }
    }
}

/**
 * The hat in a 100×100 unit box scaled to the canvas: a red cap whose tip folds over to the left,
 * a white fur band, a white pompom on the tip, the whole hat tilted 33° to the left (slipping off the
 * left side) around the band centre ([SantaHatInsets.PIVOT_X], [SantaHatInsets.PIVOT_Y]). After the
 * tilt the hat spans x −57…+34, y −54…+25 units around that centre (sampled numerically); parts outside the box are
 * still drawn (the Canvas does not clip), the window margin covers the left/top overhang.
 */
private fun DrawScope.drawSantaHat(red: Color, fur: Color, shade: Color) {
    val u = size.minDimension / 100f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)

    val redDark = lerp(red, shade, 0.35f)
    val redLight = lerp(red, fur, 0.18f)
    val furShade = lerp(fur, shade, 0.22f)

    rotate(degrees = SantaHatInsets.TILT_DEG, pivot = p(SantaHatInsets.PIVOT_X, SantaHatInsets.PIVOT_Y)) {
        // Cap: left edge up to the fold, under the drooping tip, back over the crest, down the right shoulder.
        val cap = Path().apply {
            moveTo(24f * u, 66f * u)
            quadraticTo(34f * u, 46f * u, 42f * u, 36f * u)
            quadraticTo(32f * u, 33f * u, 22f * u, 38f * u)
            quadraticTo(30f * u, 14f * u, 54f * u, 10f * u)
            quadraticTo(84f * u, 14f * u, 90f * u, 66f * u)
            close()
        }
        drawPath(cap, Brush.linearGradient(listOf(red, redLight), start = p(30f, 40f), end = p(90f, 30f)))

        // Soft fold: the drooping part is a shade darker.
        val fold = Path().apply {
            moveTo(42f * u, 36f * u)
            quadraticTo(32f * u, 33f * u, 22f * u, 38f * u)
            quadraticTo(30f * u, 14f * u, 54f * u, 10f * u)
            quadraticTo(44f * u, 20f * u, 42f * u, 36f * u)
            close()
        }
        drawPath(fold, Brush.linearGradient(listOf(redDark, red), start = p(24f, 36f), end = p(50f, 14f)))

        // Fur band with a darker lower half for volume.
        val bandTopLeft = p(18f, 62f)
        val bandSize = Size(76f * u, 20f * u)
        val radius = CornerRadius(10f * u, 10f * u)
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(fur, furShade), startY = 62f * u, endY = 82f * u),
            topLeft = bandTopLeft,
            size = bandSize,
            cornerRadius = radius,
        )

        // Pompom on the tip, with a soft shadow on its lower side.
        drawCircle(furShade, radius = 10f * u, center = p(21f, 39f))
        drawCircle(fur, radius = 8.5f * u, center = p(20f, 37.5f))
    }
}
