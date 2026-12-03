package com.bydmate.app.fork.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SantaHatInsetsTest {
    @Test
    fun `no overflow when the hat is not visible`() {
        assertEquals(0 to 0, SantaHatInsets.overflowPx(scale = 1f, density = 1.5f, visible = false))
        assertEquals(0 to 0, SantaHatInsets.overflowPx(scale = 2f, density = 3f, visible = false))
    }

    @Test
    fun `overflow at scale 1 and density 1`() {
        // 58 dp box: 49 units left = 28.42 -> 29 px, 46 units up = 26.68 -> 27 px.
        assertEquals(29 to 27, SantaHatInsets.overflowPx(scale = 1f, density = 1f, visible = true))
    }

    @Test
    fun `overflow scales linearly with scale and density`() {
        val (x1, y1) = SantaHatInsets.overflowPx(scale = 1f, density = 1f, visible = true)
        for ((scale, density) in listOf(0.5f to 1f, 1.5f to 1f, 2f to 1f, 1f to 1.5f, 1.25f to 2f)) {
            val k = scale * density
            val (x, y) = SantaHatInsets.overflowPx(scale, density, visible = true)
            assertTrue("x at $scale/$density = $x", abs(x - SantaHatInsets.OVERFLOW_LEFT_UNITS * 0.58f * k) < 1f)
            assertTrue("y at $scale/$density = $y", abs(y - SantaHatInsets.OVERFLOW_TOP_UNITS * 0.58f * k) < 1f)
        }
        val (x2, y2) = SantaHatInsets.overflowPx(scale = 2f, density = 1f, visible = true)
        assertTrue(x2 >= 2 * x1 - 1 && x2 <= 2 * x1)
        assertTrue(y2 >= 2 * y1 - 1 && y2 <= 2 * y1)
    }

    @Test
    fun `bad inputs give no overflow`() {
        assertEquals(0 to 0, SantaHatInsets.overflowPx(scale = 0f, density = 1f, visible = true))
        assertEquals(0 to 0, SantaHatInsets.overflowPx(scale = -1f, density = 1f, visible = true))
        assertEquals(0 to 0, SantaHatInsets.overflowPx(scale = Float.NaN, density = 1f, visible = true))
        assertEquals(0 to 0, SantaHatInsets.overflowPx(scale = 1f, density = Float.POSITIVE_INFINITY, visible = true))
    }

    @Test
    fun `margin covers the tilted hat's overhang`() {
        // Sampled extents of the -33 degree hat around the band centre: 57.3 units left, 54.1 up;
        // the band centre sits CORNER_INSET_UNITS inside the card corner.
        assertTrue(SantaHatInsets.OVERFLOW_LEFT_UNITS + SantaHatInsets.CORNER_INSET_UNITS >= 57.3f)
        assertTrue(SantaHatInsets.OVERFLOW_TOP_UNITS + SantaHatInsets.CORNER_INSET_UNITS >= 54.1f)
    }

    @Test
    fun `fur band covers the card's rounded corner`() {
        // Card corner: radius 14 dp, border 1.5 dp. Every arc point, seen in the band's own (untilted)
        // frame, must lie inside the band's straight part (half thickness 10 units, half length 28).
        val unitDp = SantaHatInsets.HAT_BOX_DP / 100f
        val inset = SantaHatInsets.CORNER_INSET_UNITS * unitDp
        val back = Math.toRadians(-SantaHatInsets.TILT_DEG.toDouble())
        for (radius in listOf(14.0, 12.5)) {
            for (deg in 180..270) {
                val a = Math.toRadians(deg.toDouble())
                val x = (14 + radius * kotlin.math.cos(a) - inset) / unitDp
                val y = (14 + radius * kotlin.math.sin(a) - inset) / unitDp
                val lx = x * kotlin.math.cos(back) - y * kotlin.math.sin(back)
                val ly = x * kotlin.math.sin(back) + y * kotlin.math.cos(back)
                assertTrue("r=$radius deg=$deg ly=$ly", abs(ly) <= 9.0)
                assertTrue("r=$radius deg=$deg lx=$lx", abs(lx) <= 28.0)
            }
        }
    }

    @Test
    fun `zero geometry is not visible`() {
        assertFalse(HatGeometry().visible)
        assertTrue(HatGeometry(33, 35, 58f).visible)
    }
}
