package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.BrickSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupSizingTest {
    private fun eq(e: CellFonts, a: CellFonts) {
        assertEquals(e.labelSp, a.labelSp, 0.01f); assertEquals(e.valueSp, a.valueSp, 0.01f); assertEquals(e.minValueSp, a.minValueSp, 0.01f)
    }
    private fun eq(e: RowSplit, a: RowSplit) {
        assertEquals(e.hero, a.hero, 0.01f); assertEquals(e.graph, a.graph, 0.01f); assertEquals(e.small, a.small, 0.01f)
    }

    @Test fun fontsSmall() = eq(CellFonts(9.6f, 22.4f, 12f), cellFonts(40f, hero = false))
    @Test fun fontsHero() = eq(CellFonts(13f, 67f, 15.6f), cellFonts(100f, hero = true))
    @Test fun fontsTiny() = eq(CellFonts(8f, 12f, 12f), cellFonts(20f, hero = false))

    @Test fun valueNeverBelowLabel() {
        for (h in 20..200 step 5) for (hero in listOf(true, false)) {
            val f = cellFonts(h.toFloat(), hero)
            assertTrue("$h $hero", f.valueSp >= f.labelSp * 1.2f - 0.01f && f.minValueSp >= f.labelSp * 1.2f - 0.01f)
        }
    }

    @Test fun graphCellLabelMatchesPlainCell() {
        for (h in 20..200 step 5) for (hero in listOf(true, false)) {
            val plain = cellFonts(h.toFloat(), hero)
            val graph = graphCellFonts(h.toFloat(), hero)
            assertEquals("$h $hero", plain.labelSp, graph.labelSp, 0.001f)
            assertTrue("$h $hero", graph.valueSp <= plain.valueSp && graph.minValueSp <= graph.valueSp)
        }
    }

    @Test fun graphCellValueTakesHalfTheRest() = eq(CellFonts(11f, 18.5f, 13.2f), graphCellFonts(60f, hero = false))

    @Test fun rowsAddUp() {
        eq(RowSplit(58f, 0f, 42f), rowSplit(100f, BrickSize.S, false)); eq(RowSplit(40f, 0f, 30f), rowSplit(100f, BrickSize.M, false))
        eq(RowSplit(30f, 26f, 22f), rowSplit(100f, BrickSize.L, true)); eq(RowSplit(28f, 0f, 24f), rowSplit(100f, BrickSize.L, false))
    }

    @Test fun fourByTwoSplitsLikeS() = eq(rowSplit(100f, BrickSize.S, false), rowSplit(100f, BrickSize.C4x2, false))
    @Test fun rowsOfNewSizes() {
        eq(RowSplit(34f, 0f, 22f), rowSplit(100f, BrickSize.C3x3, false))
        eq(RowSplit(26f, 20f, 18f), rowSplit(100f, BrickSize.C3x4, true)); eq(RowSplit(24f, 0f, 19f), rowSplit(100f, BrickSize.C3x4, false))
        eq(RowSplit(30f, 26f, 22f), rowSplit(100f, BrickSize.C4x4, true)); eq(RowSplit(28f, 0f, 24f), rowSplit(100f, BrickSize.C4x4, false))
        eq(RowSplit(100f, 0f, 0f), rowSplit(100f, BrickSize.C3x1, true)); eq(RowSplit(100f, 0f, 0f), rowSplit(100f, BrickSize.C3x1, false))
        eq(RowSplit(100f, 0f, 0f), rowSplit(100f, BrickSize.C1x1, false)); eq(RowSplit(100f, 0f, 0f), rowSplit(100f, BrickSize.C2x1, false))
    }

    /** One line: the value fills it (12..56 sp), the label is half the value within 10..22 sp — all in sp. */
    @Test fun lineFontsInSp() {
        eq(CellFonts(10f, 12f, 12f), lineFonts(10f)) // floors
        eq(CellFonts(16f, 32f, 12f), lineFonts(40f)) // label = value × 0.5
        eq(CellFonts(22f, 44f, 12f), lineFonts(55f)) // label at its 22 sp cap
        eq(CellFonts(22f, 56f, 12f), lineFonts(200f)) // value at its 56 sp cap
        for (h in 10..200 step 5) {
            val f = lineFonts(h.toFloat())
            assertEquals("$h", (f.valueSp * 0.5f).coerceIn(10f, 22f), f.labelSp, 0.001f)
        }
    }

    @Test fun columnsByWidth() = assertEquals(
        listOf(3, 2, 1, 1, 2),
        listOf(columnsFor(400f, 3), columnsFor(300f, 3), columnsFor(200f, 2), columnsFor(90f, 2), columnsFor(1000f, 2)),
    )
}
