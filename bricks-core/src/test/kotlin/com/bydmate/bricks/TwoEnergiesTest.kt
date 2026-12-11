package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Две энергии» as a brick (owner 2026-12-09): the whole page, its own design, for every car. */
class TwoEnergiesTest {
    private val spec = BrickTypes.byId(BrickTypes.TWO_ENERGIES)!!

    @Test fun theWholePageAndNothingElse() = assertEquals(listOf(BrickSize.C12x6), spec.sizes)

    @Test fun aCustomBrickWithFixedParts() {
        assertTrue(spec.custom)
        assertTrue(spec.fixedParts)
        assertTrue(spec.metrics.isEmpty())
    }

    @Test fun forEveryCar() {
        assertFalse(spec.phevOnly)
        assertTrue(Catalog.types(isPhev = false).any { it.id == BrickTypes.TWO_ENERGIES })
    }
}
