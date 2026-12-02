package com.bydmate.app.fork.tank.ui

import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.fork.ledger.data.TripTankEntity
import com.bydmate.bricks.TankCurve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class TankCurveUiTest {

    private val ru = Locale.forLanguageTag("ru")
    private val en = Locale.ENGLISH

    private fun curve(points: Int, rms: Double = 1.43, bins: List<Double> = List(10) { 6.0 }, counts: List<Int> = List(10) { 3 }) =
        TankCurve(bins.sum(), bins, counts, rms, points)

    // ---- block visibility -------------------------------------------------------------------------

    @Test fun blockShowsOnlyOnPhevWithVolume() {
        assertTrue(tankBlockShows(VehicleKind.HYBRID, "60"))
        assertTrue(tankBlockShows(VehicleKind.HYBRID, "57,5"))
        assertFalse(tankBlockShows(VehicleKind.EV, "60"))
        assertFalse(tankBlockShows(VehicleKind.UNKNOWN, "60"))
        assertFalse(tankBlockShows(VehicleKind.HYBRID, ""))
        assertFalse(tankBlockShows(VehicleKind.HYBRID, "0"))
        assertFalse(tankBlockShows(VehicleKind.HYBRID, "abc"))
        assertFalse(tankBlockShows(VehicleKind.HYBRID, "NaN"))
    }

    // ---- stats text choice ------------------------------------------------------------------------

    @Test fun noCurveOrNoPointsIsCollecting() {
        assertEquals(TankCurveStatus.Collecting, tankCurveStatus(null, ru))
        assertEquals(TankCurveStatus.Collecting, tankCurveStatus(curve(points = 0), ru))
    }

    @Test fun readyShowsPointsAndAccuracyInLocaleDecimals() {
        assertEquals(TankCurveStatus.Ready(12, "1,4"), tankCurveStatus(curve(12, rms = 1.43), ru))
        assertEquals(TankCurveStatus.Ready(12, "1.4"), tankCurveStatus(curve(12, rms = 1.43), en))
        assertEquals(TankCurveStatus.Ready(3, "0.0"), tankCurveStatus(curve(3, rms = 0.0), en))
    }

    @Test fun tankAxisDropsWholeDecimal() {
        assertEquals("60", litresText(60.0, ru, trimWhole = true))
        assertEquals("57,5", litresText(57.5, ru, trimWhole = true))
        assertEquals("60.0", litresText(60.0, en))
    }

    // ---- chart point mapping ----------------------------------------------------------------------

    @Test fun linearCurveMapsToTheDiagonal() {
        val segs = curveSegments(curve(5), w = 200f, h = 100f)
        assertEquals(10, segs.size)
        val first = segs.first()
        assertEquals(0f, first.x0, 1e-4f)
        assertEquals(100f, first.y0, 1e-4f)
        assertEquals(20f, first.x1, 1e-4f)
        assertEquals(90f, first.y1, 1e-4f)
        assertTrue(first.confident)
        assertEquals(180f, segs.last().x0, 1e-4f)
        assertEquals(10f, segs.last().y0, 1e-4f)
        assertEquals(200f, segs.last().x1, 1e-4f)
        assertEquals(0f, segs.last().y1, 1e-4f)
        // consecutive segments join at the bin edges
        segs.zipWithNext().forEach { (a, b) ->
            assertEquals(a.x1, b.x0, 1e-4f)
            assertEquals(a.y1, b.y0, 1e-4f)
        }
    }

    @Test fun bottomHeavyCurveRisesAboveTheDiagonalAndDimsSparseBins() {
        val bins = listOf(8.0, 7.5, 7.0, 6.5, 6.0, 5.5, 5.0, 5.0, 4.8, 4.7)
        val counts = listOf(0, 1, 4, 6, 8, 9, 7, 5, 2, 0)
        val c = curve(12, bins = bins, counts = counts)
        val segs = curveSegments(c, w = 100f, h = 60f)
        // at 50 %: 35 of 60 L → y = 60 - 35 = 25 (the straight line would be 30)
        assertEquals(25f, segs[4].y1, 1e-3f)
        assertEquals(listOf(false, false, true, true, true, true, true, true, false, false), segs.map { it.confident })
    }

    @Test fun yStaysInsideThePlot() {
        assertEquals(0f, yAt(70.0, 60.0, 100f), 0f)
        assertEquals(100f, yAt(-1.0, 60.0, 100f), 0f)
        assertEquals(100f, yAt(Double.NaN, 60.0, 100f), 0f)
        assertEquals(50f, xAt(50, 100f), 0f)
        assertEquals(100f, xAt(120, 100f), 0f)
    }

    // ---- trip row ---------------------------------------------------------------------------------

    @Test fun tripRowNeedsBothEdges() {
        assertNull(tankEdges(null))
        assertNull(tankEdges(TripTankEntity(1L, 64, null, 10.0, null)))
        assertNull(tankEdges(TripTankEntity(1L, null, 51, null, 12.0)))
        assertEquals(64 to 51, tankEdges(TripTankEntity(1L, 64, 51, 10.0, 18.0)))
    }

    @Test fun tripRowSplitsLabelAndValue() {
        assertEquals("Бак" to "64% → 51%", tankRowParts("Бак %1\$d%% → %2\$d%%", 64, 51))
        assertEquals("油箱" to "64% → 51%", tankRowParts("油箱 %1\$d%% → %2\$d%%", 64, 51))
        // no text before the number: the whole line is the label
        assertEquals("64% → 51%" to "", tankRowParts("%1\$d%% → %2\$d%%", 64, 51))
    }
}
