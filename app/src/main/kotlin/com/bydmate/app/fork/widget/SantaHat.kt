package com.bydmate.app.fork.widget

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.dp
import com.bydmate.app.ui.theme.SkinState
import kotlinx.coroutines.delay
import java.util.Calendar

/** The December hat is shown only when the setting is on and the device's month is December (1-based [month]). */
fun santaHatVisible(enabled: Boolean, month: Int): Boolean = enabled && month == DECEMBER

private const val DECEMBER = 12
private const val TAG = "SantaHat"

/** Hat side at widget scale 1.0; it sits inside the panel's top-left corner (the window is panel-sized). */
private const val HAT_SIZE_DP = 18f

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

private fun currentMonth(): Int =
    runCatching { Calendar.getInstance().get(Calendar.MONTH) + 1 }.getOrDefault(0)

/**
 * Draws [content] (the floating widget) and, in December with the setting on, a small tilted hat over
 * its top-left corner. The hat is drawn inside the content's own bounds, so the widget's size and
 * layout never change and nothing is clipped by the panel-sized window. The hat has no pointer input:
 * touches go to the widget exactly as before. [scaleFactor] is the widget's size setting.
 */
@Composable
fun WithSantaHat(scaleFactor: Float, content: @Composable () -> Unit) {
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
    Box {
        content()
        if (santaHatVisible(enabled, month)) {
            val palette = SkinState.palette
            val red = palette.socRed
            val fur = palette.textPrimary
            val shade = palette.navyDark
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size((HAT_SIZE_DP * scaleFactor.coerceIn(0.1f, 10f)).dp),
            ) { drawSantaHat(red = red, fur = fur, shade = shade) }
        }
    }
}

/**
 * The hat in a 100×100 unit box scaled to the canvas: a red cap whose tip folds over to the left,
 * a white fur band, a white pompom on the tip, the whole hat tilted 12° to the left. Every point
 * stays inside the box after the tilt (checked by hand: x 5…95, y 9…90).
 */
private fun DrawScope.drawSantaHat(red: Color, fur: Color, shade: Color) {
    val u = size.minDimension / 100f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)

    val redDark = lerp(red, shade, 0.35f)
    val redLight = lerp(red, fur, 0.18f)
    val furShade = lerp(fur, shade, 0.22f)

    rotate(degrees = -12f, pivot = p(56f, 72f)) {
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
