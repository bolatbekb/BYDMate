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

/** The canvas text paints (android Paint: the texts on the lifted cell are drawn skewed), built once. */
internal class SceneFonts(exo: Typeface?, manrope: Typeface?) {
    val cellValue = textPaint(exo, 32f, 300, Color(0xFFE9FFFA))
    val cellSub = textPaint(exo, 12f, 500, Color(0xFF7FF5DC))
    val cellBrand = textPaint(exo, 7f, 600, Color.White.copy(alpha = .32f), spacingPx = 3f)
    val scale = textPaint(manrope, 10.5f, 500, Color(0xFF6F7D8C), align = android.graphics.Paint.Align.RIGHT)
    val freeCaption = textPaint(manrope, 10.5f, 600, Color(0xFF7A8594), 2f)
    val free = textPaint(manrope, 22f, 300, Color(0xFFD4DBE4))
    val held = textPaint(manrope, 26f, 300, Color(0xFFFFD18A))
    val heldCaption = textPaint(manrope, 10.5f, 600, Color(0xFFF2B35B), 2f)
}

private fun textPaint(tf: Typeface?, size: Float, wght: Int, color: Color, spacingPx: Float = 0f, align: android.graphics.Paint.Align = android.graphics.Paint.Align.LEFT) =
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = tf
        textSize = size
        fontVariationSettings = "'wght' $wght"
        this.color = android.graphics.Color.argb(color.alpha, color.red, color.green, color.blue)
        letterSpacing = if (size > 0f) spacingPx / size else 0f
        textAlign = align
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

private val MatOff: Material = { f, s -> Ink3(hsl(195f, 24f, if (f == Face.PY) 10 + 12 * s else 5 + 9 * s), rgba(110, 240, 215, .2f), .7f) }
private val MatAlu: Material = { _, s -> Ink3(hsl(214f, 9f, 10 + 34 * s), rgba(255, 255, 255, .07f), .7f) }
private val MatDark: Material = { f, s -> Ink3(hsl(205f, 14f, if (f == Face.PY) 12 + 20 * s else 6 + 14 * s), rgba(127, 245, 220, .45f), .8f) }

private fun matOn(glint: Float, breath: Float): Material = { f, s ->
    Ink3(
        hsl(168f, 74f, (if (f == Face.PY) 62 + 18 * s else 14 + 44 * s) + glint * 16 + breath * 5),
        rgba(210, 255, 244, .28f + glint * .5f), .7f,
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

/** What the battery shows: [frac] of the pack lit (0..1), the big [value] on the lifted cell and its [sub] line. */
internal class BatteryLook(val frac: Float, val value: String, val sub: String)

private fun packItems(t: Float, frac: Float): List<Item3> {
    val w = CELLS * (CELL_T + CELL_GAP) - CELL_GAP
    val x0 = -w / 2
    val z0 = -CELL_L / 2
    val on = floor(frac * CELLS + 1e-6f).toInt()
    val glintAt = ((t * .2f) % 1.8f) * 22 - 3
    return List(CELLS) { i ->
        val a = x0 + i * (CELL_T + CELL_GAP)
        val g = max(0f, 1 - abs(i - glintAt) / 1.8f)
        val br = .5f + .5f * sin(t * 2.2f - i * .35f)
        Item3(Box3(a, CELL_Y0, z0, a + CELL_T, CELL_Y0 + CELL_H, z0 + CELL_L), if (i < on) matOn(g, br) else MatOff)
    }
}

/** The pack on its tray with one cell lifted out, turned to the viewer, its charge on the long side. */
internal fun DrawScope.drawBattery(t: Float, look: BatteryLook, fonts: SceneFonts) {
    val cam = Cam(cx = 300f, cy = 478f)
    val lift = 150 + 6 * sin(t * .9f)
    val tray = Box3(-150f, 0f, -162f, 150f, 10f, 162f)

    fun DrawScope.scene(c: Cam) {
        if (c.my > 0) box(c, tray, MatAlu)
        val items = packItems(t, look.frac).toMutableList()
        val b = items.removeAt(LIFTED).b.lifted(lift)
        draw3(c, items)
        if (c.my < 0) box(c, tray, MatAlu)
        // the lifted cell: turned about its centre and a quarter larger
        val hc = V3((b.x0 + b.x1) / 2, (b.y0 + b.y1) / 2, (b.z0 + b.z1) / 2)
        val ca = cos(-.67f)
        val sa = sin(-.67f)
        val k = 1.25f
        val tf: (V3) -> V3 = { p ->
            val x0 = (p.x - hc.x) * k
            val y0 = (p.y - hc.y) * k
            val z0 = (p.z - hc.z) * k
            V3(hc.x + x0 * ca + z0 * sa, hc.y + y0, hc.z - x0 * sa + z0 * ca)
        }
        box(c, b, MatDark, tf)
        val x = b.x1 + .6f
        val za0 = b.z0 + 10
        val za1 = b.z1 - 10
        val sw = (za1 - za0) / SEGMENTS
        val lit = (look.frac * SEGMENTS).roundToInt()
        for (j in 0 until SEGMENTS) {
            val za = za1 - j * sw
            val zb = za - sw + 3
            val pts = listOf(V3(x, b.y0 + 9, za), V3(x, b.y0 + 9, zb), V3(x, b.y0 + 30, zb), V3(x, b.y0 + 30, za)).map(tf)
            val ink = when {
                j < lit -> Ink3(
                    hsl(168f, 74f, if (j == lit - 1) 40 + 18 * (.5f + .5f * sin(t * 3)) else 48f),
                    rgba(210, 255, 244, .4f), .6f,
                )
                else -> Ink3(stroke = rgba(127, 245, 220, .2f), width = .6f)
            }
            quad3(c, pts, ink)
        }
        // the texts lie on the cell's side: an affine map from text space (x along the cell, y down)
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
        nc.drawText(look.value, 0f, 30f, fonts.cellValue)
        nc.drawText(look.sub, fonts.cellValue.measureText(look.value) + 10f, 30f, fonts.cellSub)
        nc.drawText("BLADE · LFP", 214f, 12f, fonts.cellBrand)
        nc.restore()
    }

    glow(300f, 470f, 320f, 60f, rgba(50, 217, 184, .2f))
    reflection(440f, 110f, .26f) { scene(cam.mirror()) }
    scene(cam)
    // the empty slot the cell came from
    val p = cam.p(-150f + LIFTED * 14 + 5, 10f, 0f)
    drawLine(
        rgba(127, 245, 220, .35f), Offset(p.x, p.y - 10), Offset(p.x, p.y - 150),
        strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 4f)),
    )
}

/* ---------------------------------------------------------------- the tank */

private const val SLICES = 12
private const val SLICE_TH = 12f

/**
 * What the tank shows: [frac] full (0..1); [scale] the six labels by the odd slices (bottom up);
 * [free] / [held] the two values by the surface with their captions.
 */
internal class TankLook(
    val frac: Float,
    val scale: List<String>,
    val free: String,
    val held: String,
    val freeCaption: String,
    val heldCaption: String,
)

/** A rounded square (superellipse) ring at height [y]. */
private fun squircle(y: Float, r: Float): List<V3> = List(40) { k ->
    val u = k / 40f * 2 * PI.toFloat()
    val c = cos(u)
    val s = sin(u)
    V3(r * sign(c) * abs(c).pow(.45f), y, r * .8f * sign(s) * abs(s).pow(.45f))
}

/** The tank cut into 12 glass slices; the full ones amber, the top one filled in part and moving with the level. */
internal fun DrawScope.drawTank(t: Float, look: TankLook, fonts: SceneFonts) {
    val cam = Cam(cx = 880f, cy = 528f)
    val gap = 7 + 3 * sin(t * .8f)
    val f = look.frac * SLICES
    val r = 100f
    val nc = drawContext.canvas.nativeCanvas

    val c0 = cam.p(0f, 0f, 0f)
    glow(c0.x, c0.y, r * 1.5f * 1.2f, r * .45f * 1.2f, rgba(0, 0, 0, .9f))
    glow(c0.x, c0.y, r * 1.4f * 1.2f, r * .4f * 1.2f, rgba(242, 160, 60, .12f))

    var surface: Float? = null
    for (k in 0 until SLICES) {
        val y0 = 4 + k * (SLICE_TH + gap)
        val fill = (f - k).coerceIn(0f, 1f)
        if (fill > 0f) {
            val a = squircle(y0, r - 4).map { cam.p(it) }
            val b = squircle(y0 + SLICE_TH * fill, r - 4).map { cam.p(it) }
            val part = fill < 1f
            paint(polyPath(hull(a + b)), Ink3(if (part) Color(0xFFB8691A) else hsl(32f, 78f, 22 + k * 2.2f)))
            paint(
                polyPath(b),
                if (part) Ink3(rgba(255, 205, 130, .9f), Color(0xFFFFE2B0), 1.2f) else Ink3(hsl(34f, 85f, 40 + k * 1.5f)),
            )
            if (part) surface = y0 + SLICE_TH * fill
        }
        val g0 = squircle(y0, r).map { cam.p(it) }
        val g1 = squircle(y0 + SLICE_TH, r).map { cam.p(it) }
        paint(
            polyPath(hull(g0 + g1)),
            Ink3(rgba(190, 215, 235, .04f), if (fill > 0f) rgba(255, 220, 170, .35f) else rgba(220, 235, 245, .22f), .9f),
        )
        if (k % 2 == 1) {
            val p = cam.p(0f, y0 + SLICE_TH / 2, 0f)
            look.scale.getOrNull(k / 2)?.let { nc.drawText(it, p.x - r - 14, p.y + 4, fonts.scale) }
        }
    }
    val yy = surface ?: (4 + floor(f) * (SLICE_TH + gap))
    val p = cam.p(0f, yy, 0f)
    tags(p.x + 108, p.y, look, fonts)
}

/** The dashed lead from the surface and the two values: free above, held below. */
private fun DrawScope.tags(x: Float, y: Float, look: TankLook, fonts: SceneFonts) {
    val w = 30f
    val tx = x + w + 8
    drawLine(
        rgba(255, 214, 150, .6f), Offset(x, y), Offset(x + w, y),
        strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 4f)),
    )
    drawCircle(Color(0xFFFFD18A), 2.5f, Offset(x, y))
    val nc = drawContext.canvas.nativeCanvas
    nc.drawText(look.freeCaption, tx, y - 30, fonts.freeCaption)
    nc.drawText(look.free, tx, y - 9, fonts.free)
    nc.drawText(look.held, tx, y + 29, fonts.held)
    nc.drawText(look.heldCaption, tx, y + 46, fonts.heldCaption)
}
