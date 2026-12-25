@file:Suppress("MagicNumber", "TooManyFunctions") // the mockup's proportions and colours

package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.skin.family
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.NewYear
import com.bydmate.bricks.SizeForm
import com.bydmate.bricks.form
import com.bydmate.bricks.sizeOf
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * «До Нового года» (owner 2026-12-25, mockup variant A «Гирлянда»): a garland of blinking lights along the top, light
 * snow, the days to the next 1 January large and the hours, minutes and seconds ticking beside them (rows) or under
 * them (1×1, 3×2). The last day shows the clock large; all of 1 January «С Новым годом!»; the year is automatic
 * ([NewYear]). The lights and the snow move only on the home page, not while editing or in the catalog; the
 * countdown ticks once a second. fork-local.
 */
@Composable
internal fun NewYearBrick(instance: BrickInstance) {
    val size = sizeOf(instance.rect) ?: BrickSize.C1x1
    val moving = !LocalBrickEditing.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L - nowMs % 1_000L)
        }
    }
    val c = NewYear.at(nowMs)
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        val start = withFrameNanos { it }
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (now - last >= FRAME_NS) {
                    last = now
                    clock.floatValue = ((now - start) / 1e9).toFloat() % LOOP_S
                }
            }
        }
    }
    val font = LocalBrickSkin.current.let { (it.numeric ?: it.text).family() }
    BrickCard {
        BoxWithConstraints(Modifier.fillMaxSize().background(BACKGROUND)) {
            val h = maxHeight.value
            val w = maxWidth.value
            val tiny = size.form == SizeForm.CELL
            val box = size.form == SizeForm.BOX
            Canvas(Modifier.fillMaxSize()) { snow(clock.floatValue, if (box) 26 else 12) }
            if (box && !c.happy) {
                Text(
                    c.year.toString(),
                    Modifier.align(if (box) Alignment.TopEnd else Alignment.CenterEnd)
                        .padding(end = (h * if (box) 0.08f else 0.12f).dp, top = (h * if (box) 0.2f else 0.12f).dp),
                    style = TextStyle(color = YEAR_MARK, fontSize = (h * if (box) 0.22f else 0.42f).sp, fontWeight = FontWeight.ExtraBold, fontFamily = font),
                    maxLines = 1,
                )
            }
            Canvas(Modifier.fillMaxWidth().height((h * if (box) 0.13f else 0.2f).coerceAtMost(26f).dp)) { garland(clock.floatValue, w) }
            val padTop = (h * if (box) 0.13f else if (tiny) 0.14f else 0.18f).dp
            Box(Modifier.fillMaxSize().padding(top = padTop, start = if (tiny) 0.dp else (h * 0.16f).dp)) {
                when {
                    c.happy -> Happy(h, tiny, box, font)
                    tiny -> TinyFace(c, h, font)
                    box -> BoxFace(c, h, font)
                    else -> RowFace(c, h, font, short = size.w < 3)
                }
            }
        }
    }
}

@Composable
private fun TinyFace(c: NewYear.Countdown, h: Float, font: FontFamily?) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (c.lastDay) {
            Text(hm(c), style = digits(h * 0.3f, font), maxLines = 1)
            Text(String.format(Locale.ROOT, "%02d", c.seconds), style = caption(h * 0.12f), maxLines = 1)
        } else {
            Text(c.days.toString(), style = digits(h * 0.42f, font), maxLines = 1)
            Text(pluralStringResource(R.plurals.new_year_days, c.days.toInt(), c.days).uppercase(Locale.getDefault()), style = caption(h * 0.085f), maxLines = 1)
            Text(hms(c, h * 0.12f, font), maxLines = 1)
        }
    }
}

@Composable
private fun RowFace(c: NewYear.Countdown, h: Float, font: FontFamily?, short: Boolean) {
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        if (!c.lastDay) {
            Text(c.days.toString(), style = digits(h * 0.74f, font), maxLines = 1)
            Box(Modifier.padding(start = (h * 0.16f).dp))
        }
        Column {
            val words = if (short && !c.lastDay) pluralStringResource(R.plurals.new_year_days, c.days.toInt(), c.days) else caption(c)
            Text(words.uppercase(Locale.getDefault()), style = caption(h * 0.13f), maxLines = 1)
            Text(hms(c, h * if (c.lastDay) 0.38f else 0.25f, font), maxLines = 1)
        }
    }
}

@Composable
private fun BoxFace(c: NewYear.Countdown, h: Float, font: FontFamily?) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        if (!c.lastDay) Text(c.days.toString(), style = digits(h * 0.4f, font), maxLines = 1)
        Text(caption(c).uppercase(Locale.getDefault()), style = caption(h * 0.07f), maxLines = 1)
        Text(hms(c, h * if (c.lastDay) 0.22f else 0.14f, font), Modifier.padding(top = (h * 0.02f).dp), maxLines = 1)
    }
}

@Composable
private fun Happy(h: Float, tiny: Boolean, box: Boolean, font: FontFamily?) {
    Box(Modifier.fillMaxSize(), contentAlignment = if (tiny) Alignment.Center else Alignment.CenterStart) {
        Text(
            stringResource(R.string.new_year_happy),
            style = digits(h * if (tiny) 0.16f else if (box) 0.17f else 0.24f, font).copy(textAlign = if (tiny) TextAlign.Center else TextAlign.Start),
            maxLines = if (tiny || box) 2 else 1,
        )
    }
}

/** «7 дней до Нового года» — the words beside the days (a row) or under them (3×2); the last day: «до Нового года». */
@Composable
private fun caption(c: NewYear.Countdown): String =
    if (c.lastDay) stringResource(R.string.new_year_until)
    else pluralStringResource(R.plurals.new_year_days, c.days.toInt(), c.days) + " " + stringResource(R.string.new_year_until)

/** «05ч 42м 17с»: the figures white, the units small and blue. */
@Composable
private fun hms(c: NewYear.Countdown, sizeSp: Float, font: FontFamily?) = buildAnnotatedString {
    val units = listOf(c.hours to stringResource(R.string.new_year_h), c.minutes to stringResource(R.string.new_year_m), c.seconds to stringResource(R.string.new_year_s))
    for ((i, p) in units.withIndex()) {
        withStyle(SpanStyle(color = Color.White, fontSize = sizeSp.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)) {
            append(String.format(Locale.ROOT, "%02d", p.first))
        }
        withStyle(SpanStyle(color = UNIT, fontSize = (sizeSp * 0.55f).sp)) { append(p.second + if (i < 2) " " else "") }
    }
}

private fun hm(c: NewYear.Countdown) = String.format(Locale.ROOT, "%02d:%02d", c.hours, c.minutes)

private fun digits(sizeSp: Float, font: FontFamily?) = TextStyle(
    color = Color.White, fontSize = sizeSp.sp, fontWeight = FontWeight.ExtraBold, fontFamily = font,
    shadow = Shadow(GLOW, blurRadius = sizeSp * 0.5f), lineHeight = (sizeSp * 1.02f).sp,
)

private fun caption(sizeSp: Float): TextStyle =
    TextStyle(color = WORD, fontSize = sizeSp.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (sizeSp * 0.15f).sp)

/** The wire sagging between hooks and a light in each sag, each blinking on its own beat. */
private fun DrawScope.garland(t: Float, widthDp: Float) {
    val n = (widthDp / 26f).toInt().coerceIn(3, 14)
    val seg = size.width / n
    val top = size.height * 0.25f
    val sag = size.height * 0.45f
    val wire = Path().apply {
        moveTo(0f, top)
        for (i in 0 until n) quadraticTo((i + 0.5f) * seg, top + sag * 2, (i + 1) * seg, top)
    }
    drawPath(wire, WIRE, style = Stroke(width = 1.5f * density))
    val r = (size.height * 0.16f).coerceIn(2f * density, 5f * density)
    for (i in 0 until n) {
        val col = LIGHTS[i % LIGHTS.size]
        val blink = 0.35f + 0.65f * abs(sin(t * (2.2f + (i % 3) * 0.7f) + i * 0.9f))
        val c = Offset((i + 0.5f) * seg, top + sag + r * 0.6f)
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.55f * blink), Color.Transparent), c, r * 3.2f), r * 3.2f, c)
        drawCircle(col.copy(alpha = blink), r, c)
    }
}

/** Light snow: flakes falling with a slight drift, the same flakes every frame (seeded by their index). */
private fun DrawScope.snow(t: Float, count: Int) {
    for (i in 0 until count) {
        val seed = i * 9301 + 49297
        val x0 = (seed % 233280) / 233280f
        val speed = 0.05f + ((seed / 7) % 100) / 1400f
        val phase = ((seed / 13) % 1000) / 1000f
        val r = (1.2f + (seed % 5) * 0.35f) * density
        val y = ((phase + t * speed) % 1f) * (size.height + 2 * r) - r
        val x = (x0 * size.width + sin(t * 0.8f + i) * 6f * density + size.width) % size.width
        drawCircle(Color.White.copy(alpha = 0.35f + (i % 4) * 0.12f), r, Offset(x, y))
    }
}

private const val FRAME_NS = 33_000_000L
private const val LOOP_S = (PI * 2000).toFloat()

private val BACKGROUND = Brush.radialGradient(listOf(Color(0xFF18324A), Color(0xFF0B111B)), center = Offset(300f, 600f), radius = 700f)
private val WORD = Color(0xFF8FB6D8)
private val UNIT = Color(0xFF8FB6D8)
private val GLOW = Color(0x8C78C8FF)
private val YEAR_MARK = Color(0x2E8FB6D8)
private val WIRE = Color(0xFF2C3E55)
private val LIGHTS = listOf(Color(0xFFFF5A5A), Color(0xFFFFD25A), Color(0xFF5AFF9B), Color(0xFF5AC8FF), Color(0xFFC78BFF))

