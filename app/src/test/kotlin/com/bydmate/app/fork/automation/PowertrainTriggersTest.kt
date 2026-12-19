package com.bydmate.app.fork.automation

import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.ui.automation.TRIGGER_PARAMS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PowertrainTriggersTest {

    private val ev = PowertrainTriggers.MODE_EV.toDouble()
    private val hev = PowertrainTriggers.MODE_HEV.toDouble()

    @Test fun `HEV only while the engine works, every other known mode is EV`() {
        assertEquals(hev, PowertrainTriggers.modeCode(3)!!, 0.0)
        assertEquals(ev, PowertrainTriggers.modeCode(1)!!, 0.0)
        assertEquals(ev, PowertrainTriggers.modeCode(2)!!, 0.0) // forced EV
        assertEquals(ev, PowertrainTriggers.modeCode(0)!!, 0.0) // stopped
    }

    @Test fun `no reading is no data, the condition stays false`() {
        assertNull(PowertrainTriggers.modeCode(null))
    }

    @Test fun `both conditions are in the catalog after the author's`() {
        val params = TRIGGER_PARAMS.map { it.param }
        assertTrue(PowertrainTriggers.PARAM_MODE in params)
        assertTrue(PowertrainTriggers.PARAM_COOLANT in params)
        assertTrue(params.indexOf(PowertrainTriggers.PARAM_MODE) > params.indexOf("Speed"))
    }

    @Test fun `an electric car is offered neither`() {
        val shown = PowertrainTriggers.visible(TRIGGER_PARAMS, VehicleKind.EV, coolantFound = true).map { it.param }
        assertFalse(PowertrainTriggers.PARAM_MODE in shown)
        assertFalse(PowertrainTriggers.PARAM_COOLANT in shown)
        assertTrue("Speed" in shown)
    }

    @Test fun `a PHEV gets the mode, the coolant only where its sensor was found`() {
        val noSensor = PowertrainTriggers.visible(TRIGGER_PARAMS, VehicleKind.HYBRID, coolantFound = false).map { it.param }
        assertTrue(PowertrainTriggers.PARAM_MODE in noSensor)
        assertFalse(PowertrainTriggers.PARAM_COOLANT in noSensor)
        val sensor = PowertrainTriggers.visible(TRIGGER_PARAMS, VehicleKind.HYBRID, coolantFound = true).map { it.param }
        assertTrue(PowertrainTriggers.PARAM_COOLANT in sensor)
    }

    @Test fun `an unknown car type still shows the mode`() {
        val shown = PowertrainTriggers.visible(TRIGGER_PARAMS, VehicleKind.UNKNOWN, coolantFound = false).map { it.param }
        assertTrue(PowertrainTriggers.PARAM_MODE in shown)
    }

    @Test fun `the mode has the two values EV and HEV`() {
        val mode = PowertrainTriggers.TRIGGER_PARAMS.first { it.param == PowertrainTriggers.PARAM_MODE }
        assertEquals(listOf(PowertrainTriggers.MODE_EV, PowertrainTriggers.MODE_HEV), mode.enumValues!!.map { it.first })
    }

    @Test fun `each category is one run, the fork's conditions inside the author's groups`() {
        val shown = PowertrainTriggers.visible(TRIGGER_PARAMS, VehicleKind.HYBRID, coolantFound = true)
        val runs = shown.map { it.categoryRes }.zipWithNext().filter { (a, b) -> a != b }.map { it.second }
        assertEquals(runs.distinct(), runs)
        // and the first group is not repeated later either
        assertFalse(shown.first().categoryRes in runs)
        assertEquals(TRIGGER_PARAMS.size, shown.size)
    }
}
