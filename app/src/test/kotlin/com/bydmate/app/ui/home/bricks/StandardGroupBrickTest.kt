package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.Thresholds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StandardGroupBrickTest {
    private val up = Thresholds(warn = 40.0, alarm = 50.0, above = true)
    private val down = Thresholds(warn = 20.0, alarm = 10.0, above = false)

    private fun num(x: Double) = MetricValue.Num(x)

    @Test fun aboveCountsFromWarnAndAlarm() {
        assertEquals(Level.OK, thresholdLevel(up, num(39.9)))
        assertEquals(Level.WARN, thresholdLevel(up, num(40.0)))
        assertEquals(Level.WARN, thresholdLevel(up, num(49.9)))
        assertEquals(Level.ALARM, thresholdLevel(up, num(50.0)))
    }

    @Test fun belowCountsDown() {
        assertEquals(Level.OK, thresholdLevel(down, num(20.1)))
        assertEquals(Level.WARN, thresholdLevel(down, num(20.0)))
        assertEquals(Level.ALARM, thresholdLevel(down, num(10.0)))
        assertEquals(Level.ALARM, thresholdLevel(down, num(3.0)))
    }

    @Test fun noThresholdsOrNoNumberIsOk() {
        assertEquals(Level.OK, thresholdLevel(null, num(1000.0)))
        assertEquals(Level.OK, thresholdLevel(up, null))
        assertEquals(Level.OK, thresholdLevel(up, MetricValue.Flag(true)))
        assertEquals(Level.OK, thresholdLevel(Thresholds(null, null), num(1000.0)))
    }

    @Test fun aSpanIsJudgedByItsFarEnd() {
        assertEquals(Level.ALARM, thresholdLevel(up, MetricValue.Span(20.0, 30.0, 55.0)))
        assertEquals(Level.WARN, thresholdLevel(down, MetricValue.Span(15.0, 30.0, 45.0)))
        assertEquals(Level.WARN, thresholdLevel(up, MetricValue.Span(null, 45.0, null)))
    }

    @Test fun widestSampleFollowsTheScale() {
        assertEquals(MetricValue.Num(999.0), widestSample(Metrics.byKey("bat.soc")!!))
        assertEquals(MetricValue.Num(-999.0), widestSample(Metrics.byKey("bat.power")!!))
        assertEquals(MetricValue.Num(9999.0), widestSample(Metrics.byKey("phev.rpm")!!))
        assertEquals(MetricValue.Span(-99.0, null, -99.0), widestSample(Metrics.byKey("bat.temp")!!))
        assertNull(widestSample(Metrics.byKey("climate.ac")!!))
    }

    @Test fun theSizeIsFittedToTheWiderMask() {
        assertEquals("000%", widerMask("87%", "999%"))
        assertEquals("00000 km", widerMask("12345 km", "999 km"))
        assertNull(widerMask("On", null))
    }

    @Test fun theApproxMarkIsPartOfTheFitTemplate() {
        // «≈38» masks to «≈00», as long as the sample «000»: the mark must widen the template, not be cut off
        assertEquals("≈000", widerMask("≈38", "999"))
        assertEquals("≈000 l", widerMask("≈38 l", "999 l"))
        assertEquals("≈00000", widerMask("≈12345", "999"))
        // the single-value brick fits the number part of the text and of the sample
        assertEquals("≈000", widerMask(splitValue("≈38 l").first, splitValue("999 l").first))
        // an exact value keeps the old template
        assertEquals("000", widerMask("38", "999"))
    }
}

class BarVisibleTest {
    @Test fun zeroBarHidden() {
        org.junit.Assert.assertFalse(barVisible(0f to 0f))
        org.junit.Assert.assertFalse(barVisible(null))
        org.junit.Assert.assertTrue(barVisible(0f to 0.3f))
    }
}

class PanelSplitTest {
    @Test fun gapIsReservedForLines() {
        val s = panelSplit(200f, status = true, week = false, lines = 3, gapDp = 6f)
        org.junit.Assert.assertEquals(200f, s.status + s.cells + s.line * 3 + 6f, 0.001f)
    }
}
