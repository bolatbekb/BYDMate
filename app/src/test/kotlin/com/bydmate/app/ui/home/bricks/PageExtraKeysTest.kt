package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickPage
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.CellRect
import com.bydmate.bricks.ExtraNeed
import com.bydmate.bricks.STANDARD_DESIGN
import com.bydmate.bricks.enabledKeys
import com.bydmate.bricks.extraNeeds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page's extra sources follow only the metrics actually drawn ([brickShownKeys]/[pageExtraKeys]), so a
 * size-hidden metric (the «+N») stops its source (coolant poll, motor temps, cells); the value snapshot
 * ([pageKeys]) still carries every enabled metric, so no drawn value ever falls back to a dash.
 */
class PageExtraKeysTest {
    private fun tile(typeId: String, w: Int, h: Int, hero: String? = null) =
        BrickInstance("b", typeId, STANDARD_DESIGN, CellRect(0, 0, w, h), BrickSettings(hero = hero))

    private val drive = BrickTypes.DRIVE
    private val motorTemp = "drive.motorTempF"

    @Test fun tinyGroupShowsOnlyItsHero() {
        assertEquals(listOf("drive.speed"), brickShownKeys(tile(drive, 1, 1), isPhev = false, cellDiag = false))
    }

    @Test fun sizeHiddenExtraSourceMetricDropsItsNeed() {
        val shown = brickShownKeys(tile(drive, 1, 1), isPhev = false, cellDiag = false)
        assertFalse(motorTemp in shown)
        assertFalse(ExtraNeed.MOTOR_TEMPS in extraNeeds(shown.toSet()))
        // the full enabled set (what the value snapshot uses) still needs the source
        val enabled = enabledKeys(BrickSettings(), BrickTypes.byId(drive)!!, isPhev = false, cellDiag = false)
        assertTrue(motorTemp in enabled)
        assertTrue(ExtraNeed.MOTOR_TEMPS in extraNeeds(enabled.toSet()))
    }

    @Test fun shownExtraSourceMetricKeepsItsNeed() {
        val shown = brickShownKeys(tile(drive, 1, 1, hero = motorTemp), isPhev = false, cellDiag = false)
        assertEquals(listOf(motorTemp), shown)
        assertTrue(ExtraNeed.MOTOR_TEMPS in extraNeeds(shown.toSet()))
    }

    @Test fun tachoGroupNotReducedAtBoxSize() {
        // a dial group measures its rest grid at runtime, so its box sizes keep the full set
        val shown = brickShownKeys(tile(BrickTypes.MOTORS, 4, 3), isPhev = false, cellDiag = false)
        assertTrue(motorTemp in shown)
        // but a dial group's compact sizes draw only the hero, which is certain
        assertEquals(listOf("drive.rpmFront"), brickShownKeys(tile(BrickTypes.MOTORS, 2, 1), isPhev = false, cellDiag = false))
    }

    @Test fun nonGroupBrickKeepsFullEnabled() {
        // HEALTH self-gates its heavy collectors; the page subscription leaves its set whole
        val shown = brickShownKeys(tile(BrickTypes.HEALTH, 1, 1), isPhev = false, cellDiag = false)
        assertTrue("health.errors" in shown)
        assertTrue(ExtraNeed.DTC in extraNeeds(shown.toSet()))
    }

    @Test fun pageDropsHiddenNeedButSnapshotKeepsTheMetric() {
        val page = BrickPage("p", listOf(tile(drive, 1, 1)))
        assertFalse(ExtraNeed.MOTOR_TEMPS in extraNeeds(pageExtraKeys(page, isPhev = false, cellDiag = false)))
        assertTrue(motorTemp in pageKeys(page, isPhev = false, cellDiag = false))
    }
}
