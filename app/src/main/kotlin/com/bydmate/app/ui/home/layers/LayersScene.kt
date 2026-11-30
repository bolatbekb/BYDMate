@file:Suppress("TooManyFunctions") // one scene: the pack, the tank, the boards and their materials

package com.bydmate.app.ui.home.layers

import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.PI

/*
 * The two objects of the «Слои» home, drawn in the mockup's 1280 x 720 units (the caller scales):
 * the Blade pack with one cell lifted out (variant 2 of the blade series), and the fuel tank cut
 * into 12 slices (variant 3 of the tank series). Port of …-gallery-blade2.html, functions blade() and TK.t3.
 */

/**
 * The scene's colours from the Graphite colour scheme (owner, 2026-11-30): the pack takes the hue of the
 * scheme's electric colour, the tank the hue of its fuel colour; lightness stays the scene's own.
 */
internal class SceneColors(val electric: Color, val fuel: Color, val label: Color) {
    val eHue = hueSat(electric)[0]
    val eSat = (hueSat(electric)[1] * 100).coerceIn(40f, 80f)
    val fHue = hueSat(fuel)[0]
    val fSat = (hueSat(fuel)[1] * 100).coerceIn(45f, 90f)

    /** The light tints: edges, strokes and captions. */
    val eLight = lerp(electric, Color.White, .55f)
    val fLight = lerp(fuel, Color.White, .5f)
}

private fun hueSat(c: Color): FloatArray = FloatArray(3).also { ColorUtils.colorToHSL(c.toArgb(), it) }

/** The canvas text paints (android Paint: the texts on the floating boards are drawn skewed), built once per scheme. */
internal class SceneFonts(exo: Typeface?, manrope: Typeface?, val c: SceneColors) {
    val tealValue = textPaint(exo, 32f, 300, lerp(c.electric, Color.White, .85f))
    val tealSub = textPaint(exo, 12f, 600, c.eLight, spacingPx = 2f)
    val brand = textPaint(exo, 7f, 600, Color.White.copy(alpha = .32f), spacingPx = 3f)
    val amberValue = textPaint(manrope, 32f, 300, lerp(c.fuel, Color.White, .8f))
    val amberSub = textPaint(manrope, 12f, 700, c.fuel, spacingPx = 2f)
    val scale = textPaint(manrope, 10.5f, 500, c.label).apply { textAlign = android.graphics.Paint.Align.RIGHT }
}

private fun textPaint(tf: Typeface?, size: Float, wght: Int, color: Color, spacingPx: Float = 0f) =
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = tf
        textSize = size
        fontVariationSettings = "'wght' $wght"
        this.color = android.graphics.Color.argb(color.alpha, color.red, color.green, color.blue)
        letterSpacing = if (size > 0f) spacingPx / size else 0f
    }

/* ---------------------------------------------------------------- shared */

internal fun DrawScope.glow(cx: Float, cy: Float, rx: Float, ry: Float, color: Color) {
    val c = Offset(cx, cy)
    scale(1f, ry / rx, pivot = c) {
        drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center = c, radius = rx), radius = rx, center = c)
    }
}

/** The floor reflection: [scene] mirrored, faded out from [floorY] over [fade], at [alpha]. */
private fun DrawScope.reflection(floorY: Float, fade: Float, alpha: Float, scene: DrawScope.() -> Unit) {
    // only the strip under the floor shows the mirror: a small layer keeps the head unit's fill rate down
    val bounds = Rect(-60f, floorY, 720f, floorY + fade)
    drawContext.canvas.saveLayer(bounds, Paint().apply { this.alpha = alpha })
    scene()
    drawRect(
        Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = floorY, endY = floorY + fade),
        topLeft = bounds.topLeft, size = bounds.size, blendMode = BlendMode.DstIn,
    )
    drawContext.canvas.restore()
}

private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r, g, b, (a * 255).roundToInt().coerceIn(0, 255))

/* ---------------------------------------------------------------- the pack */

private fun matOff(c: SceneColors): Material = { f, s ->
    Ink3(hsl(c.eHue + 27, 24f, if (f == Face.PY) 10 + 12 * s else 5 + 9 * s), c.eLight.copy(alpha = .2f), .7f)
}
private val MatAlu: Material = { _, s -> Ink3(hsl(214f, 9f, 10 + 34 * s), rgba(255, 255, 255, .07f), .7f) }
private fun matDark(c: SceneColors): Material = { f, s ->
    Ink3(hsl(c.eHue + 37, 14f, if (f == Face.PY) 12 + 20 * s else 6 + 14 * s), c.eLight.copy(alpha = .45f), .8f)
}

private fun matOn(c: SceneColors, glint: Float, breath: Float): Material = { f, s ->
    Ink3(
        hsl(c.eHue, c.eSat, (if (f == Face.PY) 62 + 18 * s else 14 + 44 * s) + glint * 16 + breath * 5),
        lerp(c.eLight, Color.White, .5f).copy(alpha = (.28f + glint * .5f).coerceAtMost(1f)), .7f,
    )
}

private const val CELLS = 20
private const val CELL_T = 10f
private const val CELL_GAP = 4f
private const val CELL_L = 300f
private const val CELL_H = 74f
private const val CELL_Y0 = 10f
private const val LIFTED = 7
private const val SEGMENTS = 20

/** What the battery shows: [frac] of the pack lit (0..1); the board over it shows [value] and its [sub] caption. */
internal class BatteryLook(val frac: Float, val value: String, val sub: String)

private fun packItems(t: Float, frac: Float, c: SceneColors): List<Item3> {
    val w = CELLS * (CELL_T + CELL_GAP) - CELL_GAP
    val x0 = -w / 2
    val z0 = -CELL_L / 2
    val on = floor(frac * CELLS + 1e-6f).toInt()
    val off = matOff(c)
    val glintAt = ((t * .2f) % 1.8f) * 22 - 3
    return List(CELLS) { i ->
        val a = x0 + i * (CELL_T + CELL_GAP)
        val g = max(0f, 1 - abs(i - glintAt) / 1.8f)
        val br = .5f + .5f * sin(t * 2.2f - i * .35f)
        Item3(Box3(a, CELL_Y0, z0, a + CELL_T, CELL_Y0 + CELL_H, z0 + CELL_L), if (i < on) matOn(c, g, br) else off)
    }
}

/** How a floating board is painted: its body, the lit segments by their glow (0..1), the texts. */
private class BoardInk(
    val body: Material,
    val lit: (pulse: Float) -> Color,
    val litStroke: Color,
    val offStroke: Color,
    val text: BoardPaints,
)

/** The three text paints of a board: the big value, its caption, the small brand line. */
private class BoardPaints(val value: android.graphics.Paint, val sub: android.graphics.Paint, val brand: android.graphics.Paint)

/** What a board says and how it sits: turned by [angle], [frac] of its segments lit, [value] and [sub], an optional [brand]. */
private class BoardText(
    val angle: Float, val frac: Float, val value: String, val sub: String, val brand: String? = null, val k: Float = BOARD_K,
)

private fun tealBoard(f: SceneFonts): BoardInk {
    val c = f.c
    return BoardInk(
        matDark(c), { hsl(c.eHue, c.eSat, 40 + 18 * it) }, lerp(c.eLight, Color.White, .5f).copy(alpha = .4f),
        c.eLight.copy(alpha = .2f), BoardPaints(f.tealValue, f.tealSub, f.brand),
    )
}

private fun amberBoard(f: SceneFonts): BoardInk {
    val c = f.c
    val body: Material = { face, s ->
        Ink3(hsl(c.fHue - 4, 22f, if (face == Face.PY) 12 + 20 * s else 6 + 14 * s), c.fLight.copy(alpha = .45f), .8f)
    }
    return BoardInk(
        body, { hsl(c.fHue, c.fSat, 42 + 16 * it) }, lerp(c.fLight, Color.White, .4f).copy(alpha = .45f),
        c.fLight.copy(alpha = .22f), BoardPaints(f.amberValue, f.amberSub, f.brand),
    )
}

/** The battery board turns its face right, the tank board left: a mirrored pair. */
private const val BOARD_ANGLE_BATTERY = -.67f
private const val BOARD_ANGLE_TANK = -1.27f

/**
 * A floating board: box [b] turned by the text's angle about its centre and a quarter larger, part of
 * its segments lit along the long face, the value and its caption written on that face above them.
 */
private fun DrawScope.board(c: Cam, b: Box3, t: Float, text: BoardText, ink: BoardInk) {
    val k = text.k
    val angle = text.angle
    val hc = V3((b.x0 + b.x1) / 2, (b.y0 + b.y1) / 2, (b.z0 + b.z1) / 2)
    val ca = cos(angle)
    val sa = sin(angle)
    val tf: (V3) -> V3 = { p ->
        val x0 = (p.x - hc.x) * k
        val y0 = (p.y - hc.y) * k
        val z0 = (p.z - hc.z) * k
        V3(hc.x + x0 * ca + z0 * sa, hc.y + y0, hc.z - x0 * sa + z0 * ca)
    }
    box(c, b, ink.body, tf)
    val x = b.x1 + .6f
    val za0 = b.z0 + 10
    val za1 = b.z1 - 10
    val sw = (za1 - za0) / SEGMENTS
    val lit = (text.frac * SEGMENTS).roundToInt()
    for (j in 0 until SEGMENTS) {
        val za = za1 - j * sw
        val zb = za - sw + 3
        val pts = listOf(V3(x, b.y0 + 9, za), V3(x, b.y0 + 9, zb), V3(x, b.y0 + 30, zb), V3(x, b.y0 + 30, za)).map(tf)
        val paint = if (j < lit) {
            Ink3(ink.lit(if (j == lit - 1) .5f + .5f * sin(t * 3) else .45f), ink.litStroke, .6f)
        } else {
            Ink3(stroke = ink.offStroke, width = .6f)
        }
        quad3(c, pts, paint)
    }
    // the texts lie on the board's face: an affine map from text space (x along the board, y down)
    val o = tf(V3(x, b.y1 - 8, za1))
    val p0 = c.p(o)
    val pu = c.p(tf(V3(x, b.y1 - 8, za1 - 1)))
    val pv = c.p(tf(V3(x, b.y1 - 9, za1)))
    val m = android.graphics.Matrix().apply {
        setValues(floatArrayOf(pu.x - p0.x, pv.x - p0.x, p0.x, pu.y - p0.y, pv.y - p0.y, p0.y, 0f, 0f, 1f))
    }
    val nc = drawContext.canvas.nativeCanvas
    nc.save()
    nc.concat(m)
    nc.drawText(text.value, 0f, 30f, ink.text.value)
    nc.drawText(text.sub, ink.text.value.measureText(text.value) + 12f, 30f, ink.text.sub)
    text.brand?.let { nc.drawText(it, 214f, 12f, ink.text.brand) }
    nc.restore()
}

/** The pack on its tray with one cell lifted out as a board, turned to the viewer, the charge on its long side. */
internal fun DrawScope.drawBattery(t: Float, look: BatteryLook, fonts: SceneFonts) {
    val cam = Cam(cx = 300f, cy = 478f)
    val lift = 150 + 6 * sin(t * .9f)
    val tray = Box3(-150f, 0f, -162f, 150f, 10f, 162f)
    val ink = tealBoard(fonts)

    fun DrawScope.scene(c: Cam) {
        if (c.my > 0) box(c, tray, MatAlu)
        val items = packItems(t, look.frac, fonts.c).toMutableList()
        val b = items.removeAt(LIFTED).b.lifted(lift)
        draw3(c, items)
        if (c.my < 0) box(c, tray, MatAlu)
        board(c, b, t, BoardText(BOARD_ANGLE_BATTERY, look.frac, look.value, look.sub, "BLADE · LFP"), ink)
    }

    glow(300f, 470f, 320f, 60f, fonts.c.electric.copy(alpha = .2f))
    reflection(440f, 110f, .26f) { scene(cam.mirror()) }
    scene(cam)
    // the empty slot the cell came from
    val p = cam.p(-150f + LIFTED * 14 + 5, 10f, 0f)
    drawLine(
        fonts.c.eLight.copy(alpha = .35f), Offset(p.x, p.y - 10), Offset(p.x, p.y - 150),
        strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 4f)),
    )
}

/* ---------------------------------------------------------------- the tank */

private const val SLICES = 12
private const val SLICE_TH = 12f

/** What the tank shows: [frac] full (0..1); [scale] the six labels by the odd slices (bottom up); the board's [value] and [sub]. */
internal class TankLook(val frac: Float, val scale: List<String>, val value: String, val sub: String)

/** A rounded square (superellipse) ring at height [y]. */
private fun squircle(y: Float, r: Float): List<V3> = List(40) { k ->
    val u = k / 40f * 2 * PI.toFloat()
    val c = cos(u)
    val s = sin(u)
    V3(r * sign(c) * abs(c).pow(.45f), y, r * TANK_DEPTH * sign(s) * abs(s).pow(.45f))
}

/** The tank cut into 12 glass slices, the full ones amber, the top one filled in part; a board floats above it. */
/**
 * [boardK] sizes the tank's board: the tank is drawn at a smaller scale than the pack, so its board is
 * enlarged by the ratio to match the battery's board on screen (owner, 2026-11-30).
 */
internal fun DrawScope.drawTank(t: Float, look: TankLook, fonts: SceneFonts, boardK: Float = BOARD_K) {
    val fc = fonts.c
    val cam = Cam(cx = 880f, cy = 528f)
    val gap = 7 + 3 * sin(t * .8f)
    val f = look.frac * SLICES
    val r = 100f
    val nc = drawContext.canvas.nativeCanvas

    val c0 = cam.p(0f, 0f, 0f)
    glow(c0.x, c0.y, r * 1.5f * 1.2f, r * .45f * 1.2f, rgba(0, 0, 0, .9f))
    glow(c0.x, c0.y, r * 1.4f * 1.2f, r * .4f * 1.2f, fc.fuel.copy(alpha = .12f))

    for (k in 0 until SLICES) {
        val y0 = 4 + k * (SLICE_TH + gap)
        val fill = (f - k).coerceIn(0f, 1f)
        if (fill > 0f) {
            val a = squircle(y0, r - 4).map { cam.p(it) }
            val b = squircle(y0 + SLICE_TH * fill, r - 4).map { cam.p(it) }
            val part = fill < 1f
            paint(polyPath(hull(a + b)), Ink3(if (part) hsl(fc.fHue - 6, fc.fSat * .85f, 41f) else hsl(fc.fHue - 2, fc.fSat * .9f, 22 + k * 2.2f)))
            paint(
                polyPath(b),
                if (part) Ink3(fc.fLight.copy(alpha = .9f), lerp(fc.fLight, Color.White, .4f), 1.2f) else Ink3(hsl(fc.fHue, fc.fSat, 40 + k * 1.5f)),
            )
        }
        val g0 = squircle(y0, r).map { cam.p(it) }
        val g1 = squircle(y0 + SLICE_TH, r).map { cam.p(it) }
        paint(
            polyPath(hull(g0 + g1)),
            Ink3(rgba(190, 215, 235, .04f), if (fill > 0f) fc.fLight.copy(alpha = .35f) else rgba(220, 235, 245, .22f), .9f),
        )
        if (k % 2 == 1) {
            val p = cam.p(0f, y0 + SLICE_TH / 2, 0f)
            look.scale.getOrNull(k / 2)?.let { nc.drawText(it, p.x - r * 1.32f - 10, p.y + 4, fonts.scale) }
        }
    }
    // the board: above the top slice, bobbing against the battery's board
    val top = 4 + SLICES * (SLICE_TH + 10f)
    // the board grows about its centre: lift it so its lower edge keeps the gap over the tank
    val y0 = top + TANK_BOARD_GAP + CELL_H / 2 * (boardK - 1) - 6 * sin(t * .9f)
    val b = Box3(-CELL_T / 2, y0, -TANK_BOARD_L / 2, CELL_T / 2, y0 + CELL_H, TANK_BOARD_L / 2)
    board(cam, b, t, BoardText(BOARD_ANGLE_TANK, look.frac, look.value, look.sub, k = boardK), amberBoard(fonts))
}

private const val TANK_BOARD_GAP = 4f
private const val TANK_BOARD_L = 300f

/** The boards are a quarter larger than a cell. */
internal const val BOARD_K = 1.25f

/** Depth of the tank against its width (owner, 2026-11-30: «чуть длиннее»; was 0.8). */
private const val TANK_DEPTH = 1.05f
