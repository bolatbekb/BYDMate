package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SizeRuleTest {

    @Test fun formByWidthAndHeight() {
        assertEquals(SizeForm.CELL, BrickSize.C1x1.form)
        assertEquals(SizeForm.ROW, BrickSize.C5x1.form)
        assertEquals(SizeForm.COLUMN, BrickSize.C1x2.form)
        assertEquals(SizeForm.BOX, BrickSize.C4x2.form)
        assertEquals(SizeForm.PAGE, BrickSize.C12x6.form)
        assertEquals(SizeForm.PAGE, BrickSize.C4x6.form)
    }

    @Test fun scaleByCells() {
        listOf(BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1, BrickSize.C1x2).forEach { assertEquals(it.name, SizeScale.S, it.scale) }
        listOf(BrickSize.C5x1, BrickSize.S, BrickSize.C4x2, BrickSize.C3x3).forEach { assertEquals(it.name, SizeScale.M, it.scale) }
        listOf(BrickSize.M, BrickSize.C3x4, BrickSize.C4x4, BrickSize.L, BrickSize.C12x6).forEach { assertEquals(it.name, SizeScale.L, it.scale) }
    }

    @Test fun commonIsNoColumnAndNoPage() {
        assertEquals(
            BrickSize.entries.filter { it.form != SizeForm.COLUMN && it.form != SizeForm.PAGE && !(it.form == SizeForm.ROW && it.w > ROW_MAX_W) },
            BrickSize.COMMON,
        )
        assertEquals(BrickSize.COMMON.size + 1, SizeRule.COMMON_WIDE.sizes.size)
        assertTrue(BrickSize.C6x1 in SizeRule.COMMON_WIDE.sizes)
    }

    @Test fun boundsAndShape() {
        val keys = SizeRule.COMMON.copy(notTallerThanWide = true)
        assertTrue(keys.accepts(BrickSize.C4x4))
        assertFalse(keys.accepts(BrickSize.C3x4))
        val photo = SizeRule(setOf(SizeForm.BOX), minW = 3)
        assertFalse(photo.accepts(BrickSize.C5x1))
        assertTrue(photo.accepts(BrickSize.S))
        assertEquals(listOf(BrickSize.C4x6, BrickSize.C5x6, BrickSize.C6x6, BrickSize.C7x6, BrickSize.C8x6), BrickSize.APP_TILE)
        assertEquals(listOf(BrickSize.C12x6), SizeRule.WHOLE_PAGE.sizes)
    }

    @Test fun onlyKeepsItsOrder() {
        val r = SizeRule.only(BrickSize.C4x2, BrickSize.C1x1)
        assertEquals(listOf(BrickSize.C4x2, BrickSize.C1x1), r.sizes)
        assertFalse(r.accepts(BrickSize.C2x1))
    }
}
