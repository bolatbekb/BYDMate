package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisusTypeTest {
    @Test fun `disus is a car-group tile with its own design and its three sizes`() {
        val spec = BrickTypes.byId(BrickTypes.DISUS)!!
        // own render, but not «custom»: it stays in the «Машина» group of the catalog (like weather/clock)
        assertFalse(spec.custom)
        assertFalse(spec.phevOnly)
        assertEquals(CatalogGroup.CAR, spec.group)
        // status-only at 1×1 and 1×2 (tall), status + big numbers at 4×2 (owner 2026-12-20)
        assertEquals(listOf(BrickSize.C1x1, BrickSize.C1x2, BrickSize.C4x2), spec.sizes)
        assertEquals(CatalogTab.STANDARD, spec.catalogTab)
        assertFalse(BrickSize.C1x2 in BrickSize.COMMON) // suspension-only, not offered on other tiles
    }
}
