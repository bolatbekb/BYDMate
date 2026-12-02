@file:Suppress("TooManyFunctions") // one small draw function per icon plus the keyframe helpers

package com.bydmate.app.ui.home.bricks.wx

import android.os.SystemClock
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.bricks.WeatherCond
import com.bydmate.bricks.WxArt
import com.bydmate.bricks.wxArt
import kotlinx.coroutines.delay
import kotlin.math.min

/**
 * A weather icon from the owner's mockups (the `*.dc.html` exports in `tmp/wx-mockups-src`, the `<g id="ic-…">` defs),
 * drawn in their 64 × 64 viewBox scaled to the largest centred square of [modifier] and clipped to it
 * like the inline SVG. With [animate] the hero's motion runs (rays turn 40 s, drops fall 1.5 s, the bolt
 * flashes 4 s, flakes drift 3.2 s, stars twinkle 3 s — the mockup CSS keyframes) in ~20 steps a second, in
 * its own layer, so a step redraws only the icon, not the card or the home around it; without it the icon
 * is the still first frame and costs no frames. [alpha] fades the whole icon as one layer. The hero's
 * drop shadow and the `contentDescription` are the caller's.
 */
@Composable
fun WxArtIcon(art: WxArt, animate: Boolean, modifier: Modifier, alpha: Float = 1f) {
    val clock: State<Float>? = if (animate && art.moves) rememberWxClock() else null
    val layer = when {
        alpha < 1f -> Modifier.graphicsLayer { this.alpha = alpha }
        clock != null -> Modifier.graphicsLayer()
        else -> Modifier
    }
    Canvas(modifier.then(layer)) {
        val side = min(size.width, size.height)
        val k = side / VIEW
        withTransform({
            translate((size.width - side) / 2f, (size.height - side) / 2f)
            scale(k, k, Offset.Zero)
            clipRect(0f, 0f, VIEW, VIEW)
        }) {
            drawArt(art, clock?.value)
        }
    }
}

/** Every condition by day (left) and night (right), still; SHOWERS, SLEET, THUNDER_HAIL are beyond the mockups. */
@Preview(widthDp = 120, heightDp = 640)
@Composable
private fun WxArtGridPreview() {
    Column(Modifier.background(Color(0xFF1B2230)).padding(4.dp)) {
        WeatherCond.entries.forEach { c ->
            Row {
                WxArtIcon(wxArt(c, true), false, Modifier.size(52.dp))
                WxArtIcon(wxArt(c, false), false, Modifier.size(52.dp))
            }
        }
    }
}

/** Whether [this] icon has anything that moves (a still one never starts the clock). */
private val WxArt.moves: Boolean
    get() = this != WxArt.CLOUD && this != WxArt.FOG && this != WxArt.MOON_CLOUD

/**
 * One linear clock for every motion, in ms over [CYCLE_MS] — a common multiple of all the periods,
 * so each one wraps seamlessly. It steps every [WX_TICK_MS] (~20 a second, not every vsync; the periods
 * are unchanged) while the screen is started and keeps its place while it is not. Read only in the draw
 * phase: a step redraws the icon's layer, never recomposes.
 */
@Composable
private fun rememberWxClock(): State<Float> {
    val clock = remember { mutableFloatStateOf(0f) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val start = SystemClock.elapsedRealtime() - clock.floatValue.toLong()
            while (true) {
                clock.floatValue = ((SystemClock.elapsedRealtime() - start) % CYCLE_MS.toLong()).toFloat()
                delay(WX_TICK_MS)
            }
        }
    }
    return clock
}

/** Draws [art] in viewBox units at clock [t] (ms), or the still frame when [t] is null. */
private fun DrawScope.drawArt(art: WxArt, t: Float?) = when (art) {
    WxArt.SUN -> drawSun(t)
    WxArt.PARTLY -> drawPartly(t)
    WxArt.CLOUD -> drawCloudy()
    WxArt.DRIZZLE -> drawDrizzle(t)
    WxArt.RAIN -> drawRain(t)
    WxArt.FOG -> drawFog()
    WxArt.STORM -> drawStorm(t)
    WxArt.SNOW -> drawSnow(t)
    WxArt.MOON -> drawMoon(t)
    WxArt.MOON_CLOUD -> drawMoonCloud()
    WxArt.SLEET -> drawSleet(t)
    WxArt.SHOWERS -> drawShowers(t)
    WxArt.STORM_HAIL -> drawStormHail(t)
}

// ---- icons (ic-…) ----

/** ic-sun: a soft glow, eight rays turning about (32, 32), the gradient disc. */
private fun DrawScope.drawSun(t: Float?) {
    drawCircle(SUN_GLOW, radius = 21f, center = Offset(32f, 32f), alpha = 0.14f)
    rotate(spinDeg(t), pivot = Offset(32f, 32f)) { drawRays(SUN_RAYS, 3.4f) }
    drawCircle(WxShapes.sunBig, radius = 13f, center = Offset(32f, 32f))
}

/** ic-partly: a small sun at (24, 24) with rays turning about it, a white cloud in front. */
private fun DrawScope.drawPartly(t: Float?) {
    rotate(spinDeg(t), pivot = Offset(24f, 24f)) { drawRays(PARTLY_RAYS, 3f) }
    drawCircle(WxShapes.sunSmall, radius = 9.5f, center = Offset(24f, 24f))
    use(6f, 9f) { drawPath(WxShapes.cloud, WxShapes.gCloud) }
}

/** ic-cloud: a dim cloud behind (75 % opacity) and a white one in front. */
private fun DrawScope.drawCloudy() {
    use(-6f, -4f) { drawPath(WxShapes.cloud, WxShapes.gCloudDim, alpha = 0.75f) }
    use(2f, 6f) { drawPath(WxShapes.cloud, WxShapes.gCloud) }
}

/** ic-drizzle: a dim cloud and three falling drops (0 / .5 / 1 s apart). */
private fun DrawScope.drawDrizzle(t: Float?) {
    use(0f, -6f) { drawPath(WxShapes.cloud, WxShapes.gCloudDim) }
    falling(t, 0f) { a -> use(23f, 50f) { drawPath(WxShapes.drop, WxShapes.gDrop, alpha = a) } }
    falling(t, DELAY_2) { a -> use(33f, 56f) { drawPath(WxShapes.drop, WxShapes.gDrop, alpha = a) } }
    falling(t, DELAY_3) { a -> use(43f, 50f) { drawPath(WxShapes.drop, WxShapes.gDrop, alpha = a) } }
}

/** ic-rain: a dim cloud and three slanted falling streaks. */
private fun DrawScope.drawRain(t: Float?) {
    use(0f, -6f) { drawPath(WxShapes.cloud, WxShapes.gCloudDim) }
    falling(t, 0f) { a -> streak(RAIN, 24f, 46f, 20.5f, 55f, 3.2f, a) }
    falling(t, DELAY_2) { a -> streak(RAIN, 34f, 48f, 30f, 59f, 3.2f, a) }
    falling(t, DELAY_3) { a -> streak(RAIN, 44f, 46f, 40.5f, 55f, 3.2f, a) }
}

/** ic-fog: a dim cloud raised a little and three haze bars, narrowing downwards. */
private fun DrawScope.drawFog() {
    use(0f, -9f) { drawPath(WxShapes.cloud, WxShapes.gCloudDim) }
    streak(FOG, 10f, 45f, 54f, 45f, 3.4f)
    streak(FOG, 16f, 52f, 48f, 52f, 3.4f)
    streak(FOG, 22f, 59f, 44f, 59f, 3.4f)
}

/** ic-storm: a flashing bolt behind a dark cloud, two smaller falling drops. */
private fun DrawScope.drawStorm(t: Float?) {
    drawPath(WxShapes.bolt, WxShapes.gBolt, alpha = flashAlpha(t))
    use(0f, -8f) { drawPath(WxShapes.cloud, WxShapes.gCloudStorm) }
    falling(t, 0f) { a -> use(17f, 47f, 0.85f) { drawPath(WxShapes.drop, WxShapes.gDrop, alpha = a) } }
    falling(t, DELAY_2) { a -> use(50f, 46f, 0.85f) { drawPath(WxShapes.drop, WxShapes.gDrop, alpha = a) } }
}

/** ic-snow: a white cloud and three drifting flakes. */
private fun DrawScope.drawSnow(t: Float?) {
    use(0f, -7f) { drawPath(WxShapes.cloud, WxShapes.gCloud) }
    drifting(t, 0f) { use(21f, 50f) { flake() } }
    drifting(t, DELAY_2) { use(32f, 57f) { flake() } }
    drifting(t, DELAY_3) { use(43f, 50f) { flake() } }
}

/** ic-moon: a faint glow, the crescent and two twinkling stars. */
private fun DrawScope.drawMoon(t: Float?) {
    drawCircle(MOON_GLOW, radius = 23f, center = Offset(35f, 33f), alpha = 0.08f)
    use(-4f, 3f) { drawPath(WxShapes.moon, WxShapes.gMoon) }
    use(50f, 18f, 0.95f) { drawPath(WxShapes.star, STAR, alpha = twinkle(t, 0f)) }
    use(57f, 35f, 0.6f) { drawPath(WxShapes.star, STAR, alpha = twinkle(t, DELAY_2)) }
}

/** ic-mooncloud: a smaller crescent behind a white cloud. */
private fun DrawScope.drawMoonCloud() {
    use(-1f, -7f, 0.72f) { drawPath(WxShapes.moon, WxShapes.gMoon) }
    use(6f, 9f) { drawPath(WxShapes.cloud, WxShapes.gCloud) }
}

// ---- beyond the mockups (owner, 2026-12-02): the same cloud, gradients and motions ----

/** Freezing drizzle / rain: a dim cloud, two falling drops and a smaller drifting flake between them. */
private fun DrawScope.drawSleet(t: Float?) {
    use(0f, -6f) { drawPath(WxShapes.cloud, WxShapes.gCloudDim) }
    falling(t, 0f) { a -> use(22f, 50f) { drawPath(WxShapes.drop, WxShapes.gDrop, alpha = a) } }
    drifting(t, DELAY_2) { use(32f, 56f, SLEET_FLAKE) { flake() } }
    falling(t, DELAY_3) { a -> use(44f, 50f) { drawPath(WxShapes.drop, WxShapes.gDrop, alpha = a) } }
}

/** Showers: a dim cloud and four denser, more slanted streaks, staggered a quarter of a fall apart. */
private fun DrawScope.drawShowers(t: Float?) {
    use(0f, -6f) { drawPath(WxShapes.cloud, WxShapes.gCloudDim) }
    falling(t, 0f) { a -> streak(RAIN, 20f, 45f, 15f, 54f, 2.8f, a) }
    falling(t, DELAY_2) { a -> streak(RAIN, 29f, 48f, 24f, 57f, 2.8f, a) }
    falling(t, DELAY_1) { a -> streak(RAIN, 38f, 45f, 33f, 54f, 2.8f, a) }
    falling(t, DELAY_3) { a -> streak(RAIN, 47f, 48f, 42f, 57f, 2.8f, a) }
}

/** Thunderstorm with hail: ic-storm's flashing bolt and dark cloud, three white pellets falling instead of drops. */
private fun DrawScope.drawStormHail(t: Float?) {
    drawPath(WxShapes.bolt, WxShapes.gBolt, alpha = flashAlpha(t))
    use(0f, -8f) { drawPath(WxShapes.cloud, WxShapes.gCloudStorm) }
    falling(t, 0f) { a -> use(17f, 48f) { drawPath(WxShapes.hail, WxShapes.gHail, alpha = a) } }
    falling(t, DELAY_2) { a -> use(50f, 47f) { drawPath(WxShapes.hail, WxShapes.gHail, alpha = a) } }
    falling(t, DELAY_3) { a -> use(45f, 57f) { drawPath(WxShapes.hail, WxShapes.gHail, alpha = a) } }
}

// ---- shared pieces ----

/** `<use transform="translate(dx dy) scale(s)">`: draws [block] in the shape's own coordinates. */
private inline fun DrawScope.use(dx: Float, dy: Float, s: Float = 1f, block: DrawScope.() -> Unit) =
    withTransform({
        translate(dx, dy)
        if (s != 1f) scale(s, s, Offset.Zero)
    }, block)

/** A round-capped line (the mockup's `<line>` with `stroke-linecap: round`). */
@Suppress("LongParameterList") // a line's two ends plus its stroke
private fun DrawScope.streak(c: Color, x1: Float, y1: Float, x2: Float, y2: Float, w: Float, alpha: Float = 1f) =
    drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = w, cap = StrokeCap.Round, alpha = alpha)

/** Eight rays, each four numbers x1 y1 x2 y2 in [rays]. */
private fun DrawScope.drawRays(rays: FloatArray, w: Float) {
    for (i in rays.indices step 4) streak(RAY, rays[i], rays[i + 1], rays[i + 2], rays[i + 3], w)
}

/** `#flake`: three strokes through the origin, 60° apart. */
private fun DrawScope.flake() {
    streak(FLAKE, 0f, -4.6f, 0f, 4.6f, 1.9f)
    streak(FLAKE, -4f, -2.3f, 4f, 2.3f, 1.9f)
    streak(FLAKE, -4f, 2.3f, 4f, -2.3f, 1.9f)
}

// ---- keyframes (the mockup CSS; a null clock is the first frame) ----

/** The clock's position in a [periodMs] loop started [delayMs] late, 0 ≤ p < 1. */
private fun phase(t: Float, periodMs: Float, delayMs: Float): Float {
    val r = (t - delayMs) % periodMs
    return (if (r < 0f) r + periodMs else r) / periodMs
}

/** `wxSpin`: 360° per 40 s, linear. */
private fun spinDeg(t: Float?): Float = if (t == null) 0f else phase(t, SPIN_MS, 0f) * 360f

/**
 * `wxFall` (1.5 s, ease-in per segment): down 5 while fading out by 60 %, jump to 4 above at 61 %,
 * back home fading in by 100 %. [draw] gets the opacity, already moved by the offset.
 */
private inline fun DrawScope.falling(t: Float?, delayMs: Float, draw: DrawScope.(alpha: Float) -> Unit) {
    if (t == null) {
        draw(1f)
        return
    }
    val p = phase(t, FALL_MS, delayMs)
    when {
        p < 0.6f -> {
            val e = EASE_IN.transform(p / 0.6f)
            translate(0f, 5f * e) { draw(1f - e) }
        }
        p < 0.61f -> {
            val e = EASE_IN.transform((p - 0.6f) / 0.01f)
            translate(0f, 5f - 9f * e) { draw(0f) }
        }
        else -> {
            val e = EASE_IN.transform((p - 0.61f) / 0.39f)
            translate(0f, -4f + 4f * e) { draw(e) }
        }
    }
}

/** `wxDrift` (3.2 s, ease-in-out per half): out to (1.6, 3) and back. */
private inline fun DrawScope.drifting(t: Float?, delayMs: Float, draw: DrawScope.() -> Unit) {
    val f = if (t == null) 0f else there(phase(t, DRIFT_MS, delayMs))
    translate(1.6f * f, 3f * f) { draw() }
}

/** `wxTw` (3 s, ease-in-out per half): opacity 1 → .3 → 1. */
private fun twinkle(t: Float?, delayMs: Float): Float =
    if (t == null) 1f else 1f - 0.7f * there(phase(t, TWINKLE_MS, delayMs))

/** 0 → 1 over the first half of [p], 1 → 0 over the second, ease-in-out each way. */
private fun there(p: Float): Float =
    if (p < 0.5f) EASE_IN_OUT.transform(p / 0.5f) else 1f - EASE_IN_OUT.transform((p - 0.5f) / 0.5f)

/** `wxFlash` (4 s, linear): steady, then two flickers (.2 and .35) between 86 % and 94 %. */
private fun flashAlpha(t: Float?): Float {
    if (t == null) return 1f
    val p = phase(t, FLASH_MS, 0f)
    var i = 1
    while (i < FLASH_AT.size - 1 && p > FLASH_AT[i]) i++
    val f = (p - FLASH_AT[i - 1]) / (FLASH_AT[i] - FLASH_AT[i - 1])
    return FLASH_OP[i - 1] + (FLASH_OP[i] - FLASH_OP[i - 1]) * f
}

// ---- shapes and gradients (<defs>), built once ----

/** The mockups' shared shapes and gradients in viewBox units. */
private object WxShapes {
    /** `#cloudShape`: three circles and a pill, one path so a faded cloud has no darker overlaps. */
    val cloud: Path = Path().apply {
        addOval(Rect(Offset(24f, 34f), 10f))
        addOval(Rect(Offset(36f, 28f), 14f))
        addOval(Rect(Offset(47f, 36f), 9f))
        addRoundRect(RoundRect(14f, 34f, 56f, 46f, CornerRadius(6f)))
    }
    val drop: Path = svg("M0 -5.5C2 -2 3.2 0.4 3.2 2.3A3.2 3.2 0 0 1 -3.2 2.3C-3.2 0.4 -2 -2 0 -5.5Z")
    val moon: Path = svg("M38 12A18 18 0 1 0 54 40A14 14 0 0 1 38 12Z")
    val star: Path = svg("M0 -4Q0 0 4 0Q0 0 0 4Q0 0 -4 0Q0 0 0 -4Z")
    val bolt: Path = svg("M34 34L24 49L31 49L27 61L42 43L35 43L39 34Z")

    /** A hail pellet (not in the mockups): a disc about the drop's width, centred on the origin. */
    val hail: Path = Path().apply { addOval(Rect(Offset.Zero, 2.8f)) }

    // userSpaceOnUse: fixed y 14 → 46 in the cloud's own coordinates.
    val gCloud = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFC2CDDE)), 14f, 46f)
    val gCloudDim = Brush.verticalGradient(listOf(Color(0xFFE1E7F0), Color(0xFF8E9AAE)), 14f, 46f)
    val gCloudStorm = Brush.verticalGradient(listOf(Color(0xFFB3BACB), Color(0xFF525C73)), 14f, 46f)

    // objectBoundingBox: spans the painted shape's bounds.
    private val sunStops = listOf(Color(0xFFFFE680), Color(0xFFFF9A2B))
    val sunBig = Brush.verticalGradient(sunStops, 32f - 13f, 32f + 13f)
    val sunSmall = Brush.verticalGradient(sunStops, 24f - 9.5f, 24f + 9.5f)
    val gDrop = vertical(drop, Color(0xFF8FD8FF), Color(0xFF2E78F2))
    val gBolt = vertical(bolt, Color(0xFFFFEE70), Color(0xFFFF9418))
    val gMoon = diagonal(moon, Color(0xFFFFF8E1), Color(0xFFEFC46A))
    val gHail = vertical(hail, Color(0xFFFFFFFF), Color(0xFFC2CDDE)) // gCloud's stops: ice-white

    private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()

    private fun vertical(p: Path, top: Color, bottom: Color): Brush {
        val b = p.getBounds()
        return Brush.verticalGradient(listOf(top, bottom), b.top, b.bottom)
    }

    /**
     * `x1=0 y1=0 x2=1 y2=1` in bounding-box units: the stripes run along the box's other diagonal, so
     * on a non-square box the user-space gradient vector is (1/w, 1/h) scaled to reach t = 1 at the far
     * corner, not the corner-to-corner line.
     */
    private fun diagonal(p: Path, from: Color, to: Color): Brush {
        val b = p.getBounds()
        val nx = 1f / b.width
        val ny = 1f / b.height
        val s = 2f / (nx * nx + ny * ny)
        return Brush.linearGradient(listOf(from, to), b.topLeft, Offset(b.left + nx * s, b.top + ny * s))
    }
}

private const val VIEW = 64f

/** The motion clock's step: 50 ms, ~20 frames a second. */
private const val WX_TICK_MS = 50L

private const val SPIN_MS = 40_000f
private const val FALL_MS = 1_500f
private const val FLASH_MS = 4_000f
private const val DRIFT_MS = 3_200f
private const val TWINKLE_MS = 3_000f
private const val DELAY_1 = 250f
private const val DELAY_2 = 500f
private const val DELAY_3 = 1_000f

/** 240 s: the least common multiple of 40, 1.5, 4, 3.2 and 3 s. */
private const val CYCLE_MS = 240_000f

private val EASE_IN = CubicBezierEasing(0.42f, 0f, 1f, 1f)
private val EASE_IN_OUT = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private val FLASH_AT = floatArrayOf(0f, 0.86f, 0.88f, 0.90f, 0.92f, 0.94f, 1f)
private val FLASH_OP = floatArrayOf(1f, 1f, 0.2f, 1f, 0.35f, 1f, 1f)

private val SUN_RAYS = floatArrayOf(
    51f, 32f, 57f, 32f, 45.4f, 45.4f, 49.7f, 49.7f, 32f, 51f, 32f, 57f, 18.6f, 45.4f, 14.3f, 49.7f,
    13f, 32f, 7f, 32f, 18.6f, 18.6f, 14.3f, 14.3f, 32f, 13f, 32f, 7f, 45.4f, 18.6f, 49.7f, 14.3f,
)
private val PARTLY_RAYS = floatArrayOf(
    37.5f, 24f, 42f, 24f, 33.5f, 33.5f, 36.7f, 36.7f, 24f, 37.5f, 24f, 42f, 14.5f, 33.5f, 11.3f, 36.7f,
    10.5f, 24f, 6f, 24f, 14.5f, 14.5f, 11.3f, 11.3f, 24f, 10.5f, 24f, 6f, 33.5f, 14.5f, 36.7f, 11.3f,
)

private val SUN_GLOW = Color(0xFFFFB52E)
private val RAY = Color(0xFFFFC24A)
private val RAIN = Color(0xFF4FA8FF)
private val FOG = Color(0xFFAEB9CA)
private val FLAKE = Color(0xFFEAF6FF)
private val MOON_GLOW = Color(0xFFFFE7A3)
private val STAR = Color(0xFFFFF1C2)

/** The sleet flake is smaller than a snow flake so the two drops stay the lead. */
private const val SLEET_FLAKE = 0.8f
