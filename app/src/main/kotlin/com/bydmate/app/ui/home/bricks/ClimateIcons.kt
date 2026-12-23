package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import com.bydmate.bricks.ClimateKey

/**
 * The «Климат: кнопки» icons (style «Ж»): a one-piece seat with wavy arrows cut through it, a solid steering
 * wheel with heat arrows above it. Drawn in a 48×48 space scaled to the canvas, on an offscreen layer so the
 * arrow parts inside the seat are cleared to real transparency — right on any skin's card. The paths are
 * parsed once (in 48-unit space; the canvas transform does the sizing); if they cannot be built the icon is
 * simply empty, never a crash. fork-local.
 */
@Composable
fun ClimateIcon(key: ClimateKey, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val art = ClimateArt.paths ?: return@Canvas
        val s = minOf(size.width, size.height) / ClimateArt.VIEW
        if (s <= 0f) return@Canvas
        runCatching {
            translate((size.width - ClimateArt.VIEW * s) / 2f, (size.height - ClimateArt.VIEW * s) / 2f) {
                scale(s, s, pivot = Offset.Zero) {
                    when (key) {
                        ClimateKey.STEERING_HEAT -> drawWheelHeat(art, color)
                        ClimateKey.SEAT_HEAT_DRIVER, ClimateKey.SEAT_HEAT_PASSENGER,
                        ClimateKey.SEAT_HEAT_REAR_LEFT, ClimateKey.SEAT_HEAT_REAR_RIGHT -> drawCutSeat(art.seat, art.heatArrows, color)
                        ClimateKey.SEAT_VENT_DRIVER, ClimateKey.SEAT_VENT_PASSENGER -> drawCutSeat(art.seat, art.ventArrows, color)
                    }
                }
            }
        }
    }
}

/** The seat filled; the arrows drawn in colour; then their parts inside the seat cleared (the cut-out). */
private fun DrawScope.drawCutSeat(seat: Path, arrows: ArrowPaths, color: Color) {
    drawPath(seat, color)
    drawArrows(arrows, color, BlendMode.SrcOver)
    clipPath(seat) { drawArrows(arrows, color, BlendMode.Clear) }
}

/** The wheel as `wheelHeatRef`: translate(0,6) scale(0.9) translate(2.6,2); the arrows above it, cut at y 14.5. */
private fun DrawScope.drawWheelHeat(art: ClimateArt.Paths, color: Color) {
    translate(0f, WHEEL_DY) {
        scale(WHEEL_SCALE, WHEEL_SCALE, pivot = Offset.Zero) {
            translate(WHEEL_IN_DX, WHEEL_IN_DY) {
                drawPath(art.wheelRing, color)
                val spoke = Stroke(width = SPOKE_W, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(art.wheelSpokes, color, style = spoke)
                drawCircle(color, radius = HUB_R, center = Offset(HUB_X, HUB_Y))
            }
        }
    }
    clipRect(0f, 0f, ClimateArt.VIEW, WHEEL_ARROWS_CLIP_Y) { drawArrows(art.wheelArrows, color, BlendMode.SrcOver) }
}

private fun DrawScope.drawArrows(a: ArrowPaths, color: Color, blend: BlendMode) {
    val shaft = Stroke(width = SHAFT_W, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val head = Stroke(width = HEAD_W, cap = StrokeCap.Round, join = StrokeJoin.Round)
    a.shafts.forEach { drawPath(it, color, style = shaft, blendMode = blend) }
    a.heads.forEach { drawPath(it, color, style = head, blendMode = blend) }
}

internal class ArrowPaths(val shafts: List<Path>, val heads: List<Path>)

/** The mockup's geometry (tmp/mockups/climate-icons.html), as SVG path data in the 48×48 space. */
internal object ClimateArt {
    const val VIEW = 48f

    /** `SEATP`: the one-piece seat, cushion on the left, backrest on the right. */
    const val SEAT_D = "M5 31 Q4.6 28.6 7.2 28.4 L24.5 27.6 Q26.4 27.5 26.9 25.6 L31.2 8 Q32 4.8 35.4 5 " +
        "Q39.6 5.4 39 9.4 L35.2 38.2 Q34.6 42.4 30.2 42.4 L12 42.4 Q8.8 42.4 8 39.4 Z"

    /** `wheelRef`'s spokes: left and right through the hub's top arc, and the bottom one. */
    const val SPOKES_D = "M11 24.6 L19 25.6 a5.4 5.4 0 0 1 10 0 L37 24.6 M24 31.4 L24 39"

    /** `arrowUp(x, y1, y2)`: a wavy shaft from y1 up to y2 and its head. */
    fun arrowUp(x: Float, y1: Float, y2: Float): Pair<String, String> =
        "M$x $y1 q-1.4 -2.6 0 -5.2 q1.4 -2.6 0 -5.2 q-1.4 -2.6 0 -5.2 L$x $y2" to
            "M${x - HEAD} ${y2 + HEAD} L$x $y2 L${x + HEAD} ${y2 + HEAD}"

    /** `arrowLeft(y, x1, x2)`: a wavy shaft from x1 left to x2 and its head. */
    fun arrowLeft(y: Float, x1: Float, x2: Float): Pair<String, String> =
        "M$x1 $y q-2.6 -1.4 -5.2 0 q-2.6 1.4 -5.2 0 L$x2 $y" to
            "M${x2 + HEAD} ${y - HEAD} L$x2 $y L${x2 + HEAD} ${y + HEAD}"

    val heatArrowsD: List<Pair<String, String>> = listOf(11f, 16.5f, 22f).map { arrowUp(it, 41f, 17f) }
    val ventArrowsD: List<Pair<String, String>> = listOf(12f, 18f, 24f).map { arrowLeft(it, 33.5f, 17f) }
    val wheelArrowsD: List<Pair<String, String>> = listOf(17f, 24f, 31f).map { arrowUp(it, 17.5f, 1.5f) }

    /** Every path string the icons parse (for the test that they all parse). */
    val allD: List<String>
        get() = listOf(SEAT_D, SPOKES_D) + (heatArrowsD + ventArrowsD + wheelArrowsD).flatMap { listOf(it.first, it.second) }

    class Paths(
        val seat: Path,
        val heatArrows: ArrowPaths,
        val ventArrows: ArrowPaths,
        val wheelRing: Path,
        val wheelSpokes: Path,
        val wheelArrows: ArrowPaths,
    )

    /** Built once on first draw; null if anything fails (the icons then draw nothing). */
    val paths: Paths? by lazy { runCatching { build() }.getOrNull() }

    private fun build(): Paths {
        val ring = Path().apply {
            fillType = PathFillType.EvenOdd
            addOval(Rect(Offset(RING_X, RING_Y), RING_OUTER))
            addOval(Rect(Offset(RING_X, RING_Y), RING_INNER))
        }
        return Paths(
            seat = svg(SEAT_D),
            heatArrows = arrows(heatArrowsD),
            ventArrows = arrows(ventArrowsD),
            wheelRing = ring,
            wheelSpokes = svg(SPOKES_D),
            wheelArrows = arrows(wheelArrowsD),
        )
    }

    private fun arrows(d: List<Pair<String, String>>) = ArrowPaths(d.map { svg(it.first) }, d.map { svg(it.second) })

    private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()

    private const val HEAD = 2.6f
    // WHEELP: a circle r 17 round (24, 26); the mask's hole r 12.4 round the same centre.
    private const val RING_X = 24f
    private const val RING_Y = 26f
    private const val RING_OUTER = 17f
    private const val RING_INNER = 12.4f
}

private const val SHAFT_W = 2.3f
private const val HEAD_W = 2.1f
private const val SPOKE_W = 4.2f
private const val HUB_R = 5.4f
private const val HUB_X = 24f
private const val HUB_Y = 26.5f
private const val WHEEL_DY = 6f
private const val WHEEL_SCALE = 0.9f
private const val WHEEL_IN_DX = 2.6f
private const val WHEEL_IN_DY = 2f
private const val WHEEL_ARROWS_CLIP_Y = 14.5f
