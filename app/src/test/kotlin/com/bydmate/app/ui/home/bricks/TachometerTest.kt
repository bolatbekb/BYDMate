package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.Tacho
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TachometerTest {
    private val speed = Tacho.scale("drive.speed")!!
    private val rpmEngine = Tacho.scale("phev.rpm")!!
    private val rpmMotor = Tacho.scale("drive.rpmFront")!!

    @Test fun needleAngle() {
        assertEquals(150f, needleAngleDeg(0f), 0.001f)
        assertEquals(270f, needleAngleDeg(0.5f), 0.001f)
        assertEquals(390f, needleAngleDeg(1f), 0.001f)
    }

    @Test fun labels() {
        assertEquals("5", tickLabel(5000.0, rpmEngine))
        assertEquals("120", tickLabel(120.0, speed))
        assertEquals("0", tickLabel(0.0, rpmMotor))
        assertEquals("16", tickLabel(16000.0, rpmMotor))
    }

    @Test fun minorTicksAtHalfStep() {
        val ticks = dialTicks(rpmEngine)
        assertEquals(13, ticks.size)
        assertEquals(7, ticks.count { it.major })
        assertEquals(500.0, ticks[1].value, 0.0)
        assertFalse(ticks[1].major)
        assertTrue(ticks.last().major)
        assertEquals(6000.0, ticks.last().value, 0.0)
    }

    @Test fun longLabelsDrawSmaller() {
        assertTrue(labelShare(speed) < labelShare(rpmEngine))
        assertEquals(labelShare(rpmEngine), labelShare(rpmMotor), 0f)
    }

    @Test fun wholeBrickWithoutOthers() {
        val l = tachoLayout(0, BrickSize.L, 400f, 300f)
        assertEquals(300f, l.side, 0.01f)
        assertEquals(0, l.grid.shown)
    }

    @Test fun wideShapeDialLeftCellsInAColumn() {
        // S on a 1920x720 unit: about 444 x 170 dp under the header
        val l = tachoLayout(2, BrickSize.S, 444f, 170f)
        assertTrue(l.beside)
        assertEquals(170f, l.side, 0.01f)
        assertEquals(2, l.grid.shown)
        assertEquals(1, l.grid.columns)
        assertEquals(2, l.grid.rows)
    }

    @Test fun dialLeavesRoomBeside() {
        // near-square body: the dial takes at most its share of the width
        val l = tachoLayout(5, BrickSize.L, 400f, 390f)
        assertTrue(l.side <= 400f * 0.6f + 0.01f)
        assertTrue(l.grid.shown > 0)
    }

    @Test fun tallShapeDialOnTopCellsInRows() {
        // 3x4 on a 2560x1440 unit: about 284 x 400 dp
        val l = tachoLayout(5, BrickSize.C3x4, 284f, 400f)
        assertFalse(l.beside)
        assertTrue(l.side <= 284f + 0.01f)
        assertTrue(l.grid.columns >= 2)
        assertTrue(l.grid.shown in 1..5)
        assertEquals(minOf(5, l.grid.columns * l.grid.rows), l.grid.shown)
    }

    @Test fun noRoomForCellsGivesTheWholeBrickToTheDial() {
        val l = tachoLayout(3, BrickSize.L, 150f, 140f)
        assertEquals(0, l.grid.shown)
        assertEquals(140f, l.side, 0.01f)
    }

    // The bug the owner saw: at 3×3 the 0.6 dial share left the rest strip under 96 dp, so nothing drew.
    @Test fun squareFitsAColumnOfReadings() {
        // 3×3 on a 2560x1440 unit: about 267 x 264 dp under the header
        val l = tachoLayout(3, BrickSize.C3x3, 267f, 264f)
        assertTrue(l.beside)
        assertTrue("rest must draw at 3x3", l.grid.shown >= 1)
        assertEquals(1, l.grid.columns)
    }

    @Test fun fourByTwoStacksAtMostTwoLines() {
        // 4×2: about 372 x 154 dp under the header
        val l = tachoLayout(3, BrickSize.C4x2, 372f, 154f)
        assertEquals(1, l.grid.columns)
        assertTrue(l.grid.rows <= 2)
        assertEquals(2, l.grid.shown)
    }

    @Test fun fourByThreeGivesUpToFourRows() {
        // 4×3 (M): about 372 x 264 dp under the header
        val l = tachoLayout(5, BrickSize.M, 372f, 264f)
        assertEquals(1, l.grid.columns)
        assertEquals(4, l.grid.rows)
        assertEquals(4, l.grid.shown)
    }

    @Test fun gridShowsInOrderAsManyAsFit() {
        val g = restGrid(6, 120f, 130f, rowsFirst = true)
        assertEquals(1, g.columns)
        assertEquals(2, g.rows)
        assertEquals(2, g.shown)
        val h = restGrid(6, 400f, 70f, rowsFirst = false)
        assertEquals(1, h.rows)
        assertEquals(3, h.columns)
        assertEquals(3, h.shown)
    }

    @Test fun neverClipsAtAnyAllowedSize() {
        for (s in BrickSize.entries) for (w in 100..1000 step 37) checkColumn(s, w)
    }

    // the inner sweep lives in its own function so the exhaustive loop nest stays shallow (detekt NestedBlockDepth)
    private fun checkColumn(s: BrickSize, w: Int) {
        for (h in 80..900 step 41) for (n in 0..5) {
            val l = tachoLayout(n, s, w.toFloat(), h.toFloat())
            assertTrue("$s $w $h $n", l.side > 0f && l.side <= minOf(w, h) + 0.01f)
            assertTrue("$s $w $h $n", l.grid.shown <= n)
        }
    }
}
