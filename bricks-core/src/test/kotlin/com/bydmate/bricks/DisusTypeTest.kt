package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisusTypeTest {
    @Test fun `disus is a car-group tile with its own design and two sizes`() {
        val spec = BrickTypes.byId(BrickTypes.DISUS)!!
        // own render, but not «custom»: it stays in the «Машина» group of the catalog (like weather/clock)
        assertFalse(spec.custom)
        assertFalse(spec.phevOnly)
        assertEquals(CatalogGroup.CAR, spec.group)
        assertEquals(listOf(BrickSize.C4x2, BrickSize.M), spec.sizes)
        assertEquals(CatalogTab.STANDARD, spec.catalogTab)
    }
}
