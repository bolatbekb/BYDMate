package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TwoHeroesTest {
    private val keys = listOf("a", "b", "c", "d")

    @Test fun twoMainMetricsFromFourCellsAcross() {
        val wide = sizedLayout(keys, "a", BrickSize.C4x2, { "number" }, hero2 = "c")
        assertEquals("a", wide.hero)
        assertEquals("c", wide.hero2)
        assertEquals(listOf("b", "d"), wide.small)
        val narrow = sizedLayout(keys, "a", BrickSize.C3x3, { "number" }, hero2 = "c")
        assertNull(narrow.hero2)
        assertEquals(listOf("b", "c", "d"), narrow.small)
    }

    @Test fun secondMustBeShownAndNotTheFirst() {
        assertNull(sizedLayout(keys, "a", BrickSize.L, { "number" }, hero2 = "zz").hero2)
        assertNull(sizedLayout(keys, "a", BrickSize.L, { "number" }, hero2 = "a").hero2)
        // no first chosen: the first shown is the first main one; the second still comes beside it
        assertEquals("a" to "b", sizedLayout(keys, null, BrickSize.L, { "number" }, hero2 = "b").let { it.hero to it.hero2 })
    }

    @Test fun starTogglesUpToTwo() {
        val s0 = BrickSettings(metrics = keys)
        val s1 = SettingsOps.toggleHero(s0, "c", shownHero = "a")
        assertEquals("a" to "c", s1.hero to s1.hero2)
        val s2 = SettingsOps.toggleHero(s1, "d", shownHero = "a")
        assertEquals("a" to "d", s2.hero to s2.hero2)
        val s3 = SettingsOps.toggleHero(s2, "a", shownHero = "a")
        assertEquals("d" to null, s3.hero to s3.hero2)
        val s4 = SettingsOps.toggleHero(s3, "d", shownHero = "d")
        assertEquals(null to null, s4.hero to s4.hero2)
        val s5 = SettingsOps.toggleHero(s0, "a", shownHero = "a")
        assertEquals("a" to null, s5.hero to s5.hero2)
    }

    @Test fun uncheckingAMainMetricMovesTheSecondUp() {
        val spec = BrickTypes.byId(BrickTypes.MOTORS)!!
        val s = BrickSettings(metrics = spec.metrics, hero = spec.metrics[0], hero2 = spec.metrics[1])
        val off = SettingsOps.toggle(s, spec, spec.metrics[0])
        assertEquals(spec.metrics[1] to null, off.hero to off.hero2)
    }

    @Test fun secondSurvivesTheLayoutJson() {
        val b = BrickInstance("x", BrickTypes.MOTORS, STANDARD_DESIGN, CellRect(0, 0, 4, 2), BrickSettings(hero = "drive.rpmFront", hero2 = "drive.rpmRear"))
        val raw = LayoutJson.encode(BrickLayout(pages = listOf(BrickPage("p", listOf(b)))))
        val back = LayoutJson.decode(raw, setOf(BrickTypes.MOTORS)) { setOf(STANDARD_DESIGN) }!!
        assertEquals("drive.rpmRear", back.pages.single().bricks.single().settings.hero2)
    }
}
