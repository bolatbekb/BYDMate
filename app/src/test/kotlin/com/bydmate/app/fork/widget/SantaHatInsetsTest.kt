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
        // 58 dp box: 56 units left = 32.48 -> 33 px, 60 units up = 34.8 -> 35 px.
        assertEquals(33 to 35, SantaHatInsets.overflowPx(scale = 1f, density = 1f, visible = true))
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
        // Sampled extents of the -20 degree hat around the band centre: 54.2 units left, 58.4 up.
        assertTrue(SantaHatInsets.OVERFLOW_LEFT_UNITS >= 54.2f)
        assertTrue(SantaHatInsets.OVERFLOW_TOP_UNITS >= 58.4f)
    }

    @Test
    fun `zero geometry is not visible`() {
        assertFalse(HatGeometry().visible)
        assertTrue(HatGeometry(33, 35, 58f).visible)
    }
}
