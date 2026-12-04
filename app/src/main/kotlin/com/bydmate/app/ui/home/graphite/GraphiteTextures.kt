package com.bydmate.app.ui.home.graphite

import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A repeating texture tile: [argb] row by row, non-premultiplied, white or black at some alpha. */
class GrTile(val width: Int, val height: Int, val argb: IntArray)

/*
 * The card materials as small seamless tiles of light and dark specks at a few percent alpha,
 * repeated over the card. Pure and deterministic (fixed seeds): the same pixels on every start,
 * so screenshots compare. Built once each, lazily, by GraphiteCard.
 */
internal object GrTextures {
    const val SAND_FINE_MAX = 40
    const val METAL_MAX = 12 // ≈ 5 %
    const val CONCRETE_MAX = 20 // pores ≈ 8 %
    const val FROSTED_MAX = 48 // ≈ 19 %
    const val HONEYCOMB_MAX = 44 // cells ≈ 17 %
    const val WOOD_MAX = 80 // grain and pores ≈ 31 %

    private const val WHITE = 0xFFFFFF

    private fun speck(alpha: Int, light: Boolean): Int = (alpha shl 24) or (if (light) WHITE else 0)

    /** Fine grey sand: every pixel a gaussian speck, light or dark, 160 × 160. */
    fun sandFine(): GrTile {
        val n = 160
        val rnd = Random(7)
        val px = IntArray(n * n) {
            val g = rnd.nextGaussian().toFloat()
            speck((abs(g) * 14f).toInt().coerceIn(0, SAND_FINE_MAX), g >= 0f)
        }
        return GrTile(n, n, px)
    }


    /**
     * Brushed metal: 1 px rows of random brightness (mostly very faint, a few brighter), each
     * swelling and fading along x so the streaks have length; 256 × 64, seamless both ways.
     */
    fun metal(): GrTile {
        val w = 256
        val h = 64
        val rnd = Random(21)
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val strength = rnd.nextFloat().pow(3) * METAL_MAX
            val isLight = rnd.nextFloat() < 0.6f
            val k = 1 + rnd.nextInt(3)
            val phase = rnd.nextFloat() * 2f * PI.toFloat()
            for (x in 0 until w) {
                val m = 0.55f + 0.45f * sin(2f * PI.toFloat() * k * x / w + phase)
                val a = (strength * m + 0.5f).toInt().coerceIn(0, METAL_MAX)
                px[y * w + x] = speck(a, isLight)
            }
        }
        return GrTile(w, h, px)
    }

    /**
     * Concrete: soft low-frequency mottling (two octaves of value noise, 3–5 %) and sparse small
     * dark pores (≈ 8 %); 256 × 256, seamless.
     */
    fun concrete(): GrTile {
        val n = 256
        val rnd = Random(31)
        val coarse = lattice(8, rnd)
        val fine = lattice(16, rnd)
        val specks = Specks(n, n)
        for (y in 0 until n) for (x in 0 until n) {
            val v = (noise(coarse, 8, x, y, n) + 0.5f * noise(fine, 16, x, y, n)) / 1.5f
            val i = y * n + x
            specks.alpha[i] = (abs(v) * 13f).toInt().coerceIn(0, 13)
            specks.light[i] = v >= 0f
        }
        repeat(170) {
            val r = 0.6f + rnd.nextFloat() * 0.7f
            specks.pore(rnd.nextFloat() * n, rnd.nextFloat() * n, r, CONCRETE_MAX.toFloat())
        }
        return specks.tile()
    }

    /** Frosted glass: a denser, slightly coarser grain than fine sand, 128 × 128. */
    fun frosted(): GrTile {
        val n = 128
        val rnd = Random(41)
        val px = IntArray(n * n) {
            val g = rnd.nextGaussian().toFloat()
            speck((abs(g) * 19f).toInt().coerceIn(0, FROSTED_MAX), g >= 0f)
        }
        return GrTile(n, n, px)
    }

    /**
     * Honeycomb: pointy-top hexagonal cells, darkened inside, with a faint light wall between
     * them, like a radiator grille. A Voronoi of the cell centres, so the walls meet exactly and
     * the 24 × 42 tile is seamless.
     */
    fun honeycomb(): GrTile {
        val w = 24
        val h = 42
        val centres = buildList {
            for (j in -1..2) for (i in -1..2) {
                add(i * w.toFloat() to j * h.toFloat())
                add(i * w + w / 2f to j * h + h / 2f)
            }
        }
        val specks = Specks(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val line = (1.6f - wallDistance(x + 0.5f, y + 0.5f, centres)).coerceIn(0f, 1f)
            if (line > 0f) {
                specks.alpha[i] = (HONEYCOMB_WALL * line).toInt()
                specks.light[i] = true
            } else {
                specks.alpha[i] = HONEYCOMB_MAX
                specks.light[i] = false
            }
        }
        return specks.tile()
    }

    /** The distance from ([x], [y]) to the wall between its two nearest [centres]: their bisector. */
    private fun wallDistance(x: Float, y: Float, centres: List<Pair<Float, Float>>): Float {
        val byDistance = centres.map { it to (x - it.first).pow(2) + (y - it.second).pow(2) }.sortedBy { it.second }
        val (c1, d1) = byDistance[0]
        val (c2, d2) = byDistance[1]
        val gap = sqrt((c2.first - c1.first).pow(2) + (c2.second - c1.second).pow(2))
        return (d2 - d1) / (2f * gap)
    }

    /**
     * Dark wood: long gently waving grain lines across the tile, mostly dark, a few light, and
     * short dark pores, 512 × 128, seamless (whole waves along x, wrapped along y). Only light
     * and dark like the others: GraphiteCard lays the warm wood tone under it.
     */
    fun wood(): GrTile {
        val w = 512
        val h = 128
        val rnd = Random(53)
        val specks = Specks(w, h)
        val twoPi = 2f * PI.toFloat()
        repeat(WOOD_LINES) {
            val y0 = rnd.nextFloat() * h
            val a1 = 2f + rnd.nextFloat() * 5f
            val k1 = 1 + rnd.nextInt(2)
            val p1 = rnd.nextFloat() * twoPi
            val a2 = rnd.nextFloat() * 2.5f
            val k2 = 3 + rnd.nextInt(4)
            val p2 = rnd.nextFloat() * twoPi
            val half = 0.3f + rnd.nextFloat() * 1.1f
            val light = rnd.nextFloat() < 0.25f
            val a = if (light) 10f + rnd.nextFloat() * 14f else 28f + rnd.nextFloat() * 44f
            for (x in 0 until w) {
                val yc = y0 + a1 * sin(twoPi * k1 * x / w + p1) + a2 * sin(twoPi * k2 * x / w + p2)
                specks.grain(x, yc, half, a, light)
            }
        }
        repeat(WOOD_PORES) {
            val x0 = rnd.nextInt(w)
            val y = rnd.nextInt(h)
            val len = 2 + rnd.nextInt(5)
            for (dx in 0 until len) {
                val i = y * w + Math.floorMod(x0 + dx, w)
                specks.alpha[i] = WOOD_MAX
                specks.light[i] = false
            }
        }
        return specks.tile()
    }

    private const val HONEYCOMB_WALL = 20 // ≈ 8 %
    private const val WOOD_LINES = 60
    private const val WOOD_PORES = 420

    /** A tile being painted: alpha and light-or-dark per pixel. */
    private class Specks(val w: Int, val h: Int) {
        val alpha = IntArray(w * h)
        val light = BooleanArray(w * h)

        /**
         * A dark round pore centred at ([cx], [cy]) with soft 1 px edges, wrapped around the tile;
         * it replaces whatever speck is under it.
         */
        fun pore(cx: Float, cy: Float, r: Float, a: Float) {
            val reach = (r + 1f).toInt() + 1
            for (dy in -reach..reach) for (dx in -reach..reach) {
                val x = floor(cx).toInt() + dx
                val y = floor(cy).toInt() + dy
                val d = sqrt((x + 0.5f - cx).pow(2) + (y + 0.5f - cy).pow(2))
                val v = (a * (r + 0.5f - d).coerceIn(0f, 1f)).toInt()
                if (v <= 0) continue
                val i = Math.floorMod(y, h) * w + Math.floorMod(x, w)
                alpha[i] = v
                light[i] = false
            }
        }

        /**
         * One column of a grain line: centred at [yc] in column [x], [half] px each side with a soft
         * 1 px edge, wrapped around the tile; it keeps whatever stronger speck is already there.
         */
        fun grain(x: Int, yc: Float, half: Float, a: Float, isLight: Boolean) {
            val reach = (half + 2f).toInt()
            for (dy in -reach..reach) {
                val y = floor(yc).toInt() + dy
                val cover = (half + 0.5f - abs(y + 0.5f - yc)).coerceIn(0f, 1f)
                val v = (a * cover).toInt()
                val i = Math.floorMod(y, h) * w + x
                if (v > alpha[i]) {
                    alpha[i] = v
                    light[i] = isLight
                }
            }
        }

        fun tile() = GrTile(w, h, IntArray(w * h) { speck(alpha[it], light[it]) })
    }

}

// Value-noise helpers, kept at file level (outside GrTextures) so the object stays small (detekt TooManyFunctions).

private fun lattice(cells: Int, rnd: Random) = FloatArray(cells * cells) { rnd.nextFloat() * 2f - 1f }

/** Smooth value noise over a [cells]² lattice that wraps, sampled at pixel ([x], [y]) of an [n]² tile. */
private fun noise(lat: FloatArray, cells: Int, x: Int, y: Int, n: Int): Float {
    val fx = (x + 0.5f) * cells / n
    val fy = (y + 0.5f) * cells / n
    val x0 = floor(fx).toInt()
    val y0 = floor(fy).toInt()
    val tx = smooth(fx - x0)
    val ty = smooth(fy - y0)
    fun at(i: Int, j: Int) = lat[Math.floorMod(j, cells) * cells + Math.floorMod(i, cells)]
    val top = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * tx
    val bottom = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * tx
    return top + (bottom - top) * ty
}

private fun smooth(t: Float) = t * t * (3f - 2f * t)
