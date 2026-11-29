package com.bydmate.app.ui.home.layers

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A tiny 3D kit for the «Слои» home: an orthographic camera, lit boxes, a painter's sort and a 2D
 * hull. A port of the mockup's canvas code (docs/superpowers/mockups/…-gallery-blade2.html), in the
 * mockup's own units: y is up, the floor is y = 0, the camera looks down at [Cam.pitch].
 */

internal data class V3(val x: Float, val y: Float, val z: Float) {
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun unaryMinus() = V3(-x, -y, -z)
    infix fun cross(o: V3) = V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    infix fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    fun norm(): V3 {
        val m = sqrt(this dot this).takeIf { it > 0f } ?: 1f
        return V3(x / m, y / m, z / m)
    }
}

internal fun avg(q: List<V3>): V3 {
    var x = 0f
    var y = 0f
    var z = 0f
    q.forEach { x += it.x; y += it.y; z += it.z }
    return V3(x / q.size, y / q.size, z / q.size)
}

/** Light from upper left, towards the viewer. */
internal val LIGHT = V3(-0.45f, 0.8f, 0.5f).norm()

/** Orthographic camera: yaw about y, then pitch; [my] = −1 is the floor mirror (the reflection). */
internal class Cam(
    val cx: Float,
    val cy: Float,
    val s: Float = 1f,
    val yaw: Float = -0.6f,
    val pitch: Float = 0.4f,
    val my: Float = 1f,
) {
    private val cY = cos(yaw)
    private val sY = sin(yaw)
    private val cP = cos(pitch)
    private val sP = sin(pitch)

    /** Camera space: x right, y up, z towards the viewer. */
    fun r(p: V3): V3 {
        val y = p.y * my
        val x1 = p.x * cY + p.z * sY
        val z1 = -p.x * sY + p.z * cY
        return V3(x1, y * cP - z1 * sP, y * sP + z1 * cP)
    }

    fun p(p: V3): Offset {
        val r = r(p)
        return Offset(cx + r.x * s, cy - r.y * s)
    }

    fun p(x: Float, y: Float, z: Float): Offset = p(V3(x, y, z))

    fun mirror() = Cam(cx, cy, s, yaw, pitch, -my)
}

internal enum class Face { PX, NX, PY, NY, PZ, NZ }

private val FACES: List<Pair<Face, IntArray>> = listOf(
    Face.PX to intArrayOf(1, 3, 7, 5),
    Face.NX to intArrayOf(0, 4, 6, 2),
    Face.PY to intArrayOf(2, 6, 7, 3),
    Face.NY to intArrayOf(0, 1, 5, 4),
    Face.PZ to intArrayOf(4, 5, 7, 6),
    Face.NZ to intArrayOf(0, 2, 3, 1),
)

/** How a face or outline is painted; a null fill or stroke is skipped. */
internal class Ink3(
    val fill: Color? = null,
    val stroke: Color? = null,
    val width: Float = 1f,
    val dash: FloatArray? = null,
)

/** The look of a box face by its side and its light (0..1). */
internal typealias Material = (face: Face, light: Float) -> Ink3?

/** Box [x0, y0, z0, x1, y1, z1]. */
internal class Box3(val x0: Float, val y0: Float, val z0: Float, val x1: Float, val y1: Float, val z1: Float) {
    fun corners(tf: ((V3) -> V3)?): List<V3> = List(8) { i ->
        val p = V3(if (i and 1 != 0) x1 else x0, if (i and 2 != 0) y1 else y0, if (i and 4 != 0) z1 else z0)
        tf?.invoke(p) ?: p
    }

    fun lifted(dy: Float) = Box3(x0, y0 + dy, z0, x1, y1 + dy, z1)
}

internal fun hsl(h: Float, s: Float, l: Float, a: Float = 1f): Color =
    Color.hsl(h, s / 100f, l.coerceIn(0f, 100f) / 100f, a.coerceIn(0f, 1f))

internal fun polyPath(pts: List<Offset>): Path = Path().apply {
    pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
    close()
}

internal fun DrawScope.paint(path: Path, ink: Ink3) {
    ink.fill?.let { drawPath(path, it) }
    ink.stroke?.let {
        drawPath(path, it, style = Stroke(width = ink.width, pathEffect = ink.dash?.let { d -> PathEffect.dashPathEffect(d) }))
    }
}

/** Draws the faces of [b] that look at the camera, each lit by [LIGHT]. */
internal fun DrawScope.box(cam: Cam, b: Box3, mat: Material, tf: ((V3) -> V3)? = null) {
    val v = b.corners(tf)
    val rv = v.map(cam::r)
    val pv = v.map { cam.p(it) }
    val cw = avg(v)
    val cr = avg(rv)
    for ((face, ix) in FACES) {
        val q = ix.map { rv[it] }
        var n = (q[1] - q[0]) cross (q[3] - q[0])
        if ((n dot (avg(q) - cr)) < 0f) n = -n
        if (n.z <= 1e-6f) continue
        val w = ix.map { v[it] }
        var nw = ((w[1] - w[0]) cross (w[3] - w[0])).norm()
        if ((nw dot (avg(w) - cw)) < 0f) nw = -nw
        val ink = mat(face, max(0f, nw dot LIGHT)) ?: continue
        paint(polyPath(ix.map { pv[it] }), ink)
    }
}

/** A box in the painter's list; [order] breaks ties between boxes that share [zb]. */
internal class Item3(val b: Box3, val mat: Material, val zb: Box3 = b, val order: Int = 0, val tf: ((V3) -> V3)? = null)

/** Far boxes first (the camera looks along −z). */
internal fun DrawScope.draw3(cam: Cam, items: List<Item3>) {
    items.map { it to avg(it.zb.corners(it.tf).map(cam::r)).z }
        .sortedWith(compareBy<Pair<Item3, Float>> { it.second }.thenBy { it.first.order * cam.my })
        .forEach { (it, _) -> box(cam, it.b, it.mat, it.tf) }
}

/** A flat polygon in the world. */
internal fun DrawScope.quad3(cam: Cam, pts: List<V3>, ink: Ink3) = paint(polyPath(pts.map { cam.p(it) }), ink)

/** Convex hull, counter-clockwise (monotone chain). */
internal fun hull(points: List<Offset>): List<Offset> {
    val p = points.sortedWith(compareBy<Offset> { it.x }.thenBy { it.y })
    if (p.size < 3) return p
    fun cr(o: Offset, a: Offset, b: Offset) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
    val lo = ArrayList<Offset>()
    for (q in p) {
        while (lo.size > 1 && cr(lo[lo.size - 2], lo[lo.size - 1], q) <= 0f) lo.removeAt(lo.size - 1)
        lo.add(q)
    }
    val up = ArrayList<Offset>()
    for (i in p.indices.reversed()) {
        val q = p[i]
        while (up.size > 1 && cr(up[up.size - 2], up[up.size - 1], q) <= 0f) up.removeAt(up.size - 1)
        up.add(q)
    }
    lo.removeAt(lo.size - 1)
    up.removeAt(up.size - 1)
    return lo + up
}
