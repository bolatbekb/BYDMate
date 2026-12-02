package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.MetricValue.Num
import com.bydmate.bricks.MetricValue.Span
import com.bydmate.bricks.Thresholds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ValueToneTest {
    @Test fun ruleWins() {
        val t = Thresholds(30.0, 40.0)
        assertNull(valueTone("climate.outside", t, Num(-10.0), true))
        assertEquals(Tone.WARN, valueTone("climate.outside", t, Num(31.0), true))
        assertEquals(Tone.ALARM, valueTone("climate.outside", t, Num(41.0), true))
    }

    @Test fun emptyRuleIsNoRule() {
        assertEquals(Tone.COLD, valueTone("climate.outside", Thresholds(null, null), Num(-10.0), true))
    }

    @Test fun scaleWithoutRule() {
        assertEquals(Tone.HOT, valueTone("bat.temp", null, Span(20.0, 30.0, 46.0), true))
        assertEquals(Tone.WARM, valueTone("climate.outside", null, Num(30.0), true))
        assertNull(valueTone("climate.outside", null, Num(20.0), true))
    }

    @Test fun switchOff() {
        assertNull(valueTone("climate.outside", null, Num(-10.0), false))
        assertEquals(Tone.ALARM, valueTone("climate.outside", Thresholds(30.0, 40.0), Num(41.0), false))
    }

    @Test fun noScaleKey() {
        assertNull(valueTone("bat.soc", null, Num(5.0), true))
    }

    @Test fun multiIgnoresRule() {
        val tyres = com.bydmate.bricks.MetricValue.Multi(listOf(20.0, 85.0, null, 30.0))
        assertEquals(Tone.HOT, valueTone("tyre.temp", Thresholds(50.0, 70.0), tyres, true))
    }
}
