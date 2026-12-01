package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsOpsTest {
    private val bat = BrickTypes.byId("battery")!!
    @Test fun toggleMaterialisesDefaults() = assertEquals(bat.defaults + "bat.insulation", SettingsOps.toggle(BrickSettings(), bat, "bat.insulation").metrics)
    @Test fun toggleOffClearsHero() = assertEquals(BrickSettings(metrics = listOf("bat.soc")),
        SettingsOps.toggle(BrickSettings(metrics = listOf("bat.soc", "bat.power"), hero = "bat.power"), bat, "bat.power"))
    @Test fun lastMetricStays() = BrickSettings(metrics = listOf("bat.soc")).let { assertEquals(it, SettingsOps.toggle(it, bat, "bat.soc")) }
    @Test fun moveWithinBounds() {
        val s = BrickSettings(metrics = listOf("bat.soc", "bat.power", "bat.temp"))
        assertEquals(listOf("bat.power", "bat.soc", "bat.temp"), SettingsOps.move(s, bat, "bat.power", -1).metrics)
        assertEquals(s, SettingsOps.move(s, bat, "bat.soc", -1)); assertEquals(s, SettingsOps.move(s, bat, "bat.temp", 1))
    }
    @Test fun thresholdsRemoved() = assertEquals(emptyMap<String, Thresholds>(),
        SettingsOps.setThresholds(BrickSettings(thresholds = mapOf("bat.soc" to Thresholds(20.0, 10.0, false))), "bat.soc", Thresholds(null, null)).thresholds)
    @Test fun titles() {
        assertNull(SettingsOps.setTitle(BrickSettings(), "   ").title)
        assertEquals("Моя", SettingsOps.setTitle(BrickSettings(), " Моя ").title)
        assertEquals(40, SettingsOps.setTitle(BrickSettings(), "x".repeat(50)).title!!.length)
    }
    @Test fun singleMetricResetsOthers() = assertEquals(BrickSettings(metrics = listOf("bat.power")), SettingsOps.setSingleMetric(
        BrickSettings(listOf("bat.soc"), views = mapOf("bat.soc" to VIEW_RING), thresholds = mapOf("bat.soc" to Thresholds(1.0, 2.0))), "bat.power"))
    @Test fun numbers() {
        assertEquals(12.5, SettingsOps.parseNumber("12,5")!!, 0.0); assertEquals(-3.0, SettingsOps.parseNumber(" -3 ")!!, 0.0)
        assertNull(SettingsOps.parseNumber("")); assertNull(SettingsOps.parseNumber("abc")); assertNull(SettingsOps.parseNumber("1e400"))
    }
}
