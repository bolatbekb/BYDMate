package com.bydmate.app.ui.home.bricks.custom.graphite

import com.bydmate.bricks.GrBlock
import com.bydmate.bricks.GrSlot
import com.bydmate.bricks.WxArrangement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The «Graphite» brick's frame and places: the Graphite home's grid without its top bar. */
class GraphiteTileGeomTest {
    private val eps = 0.01f

    /**
     * With the author's side rail the brick is narrower and taller than the home's row (owner 2026-12-12: the blocks had
     * empty space): the text grows with the extra height, every block alike, up to a fifth; never below the mockup.
     */
    @Test fun theTextGrowsWithTheExtraHeight() {
        assertEquals(1f, textBoost(TILE_MIN_H), eps)
        assertEquals(1f, textBoost(TILE_MIN_H - 100f), eps)
        assertEquals(1.1f, textBoost(TILE_MIN_H * 1.1f), eps)
        assertEquals(1.2f, textBoost(TILE_MIN_H * 1.5f), eps)
    }

    @Test fun theFrameScalesByWidthAndGrowsInHeight() {
        val exact = graphiteTileFrame(1248f, 474f) // 2496 x 948 mockup px at K = 0.5
        assertEquals(1f, exact.scale, eps)
        assertEquals(948f, exact.heightPx, eps)
        val tall = graphiteTileFrame(1256f, 600f)
        assertEquals(1256f / 1248f, tall.scale, eps)
        assertEquals(600f / tall.scale / 0.5f, tall.heightPx, 0.1f)
    }

    @Test fun aShortAreaScalesByHeightAndWidensTheColumns() {
        // shorter than the home's row: by height at 948, the row widened to fill the brick (no bands at the sides)
        val short = graphiteTileFrame(1256f, 450f)
        assertEquals(450f / 474f, short.scale, eps)
        assertEquals(948f, short.heightPx, eps)
        assertEquals(1256f / short.scale / 0.5f, short.widthPx, 0.1f)
        assertEquals(805f * short.widthPx / 2496f, short.sideColumnPx, 0.1f)
        assertEquals(2496f, graphiteTileFrame(1256f, 600f).widthPx, eps)
        assertEquals(0f, graphiteTileFrame(0f, 0f).scale, eps)
    }

    @Test fun theWideningStopsAtAQuarter() {
        val flat = graphiteTileFrame(1256f, 300f)
        assertEquals(2496f * 1.25f, flat.widthPx, 0.1f)
        assertEquals(300f / 474f, flat.scale, eps)
    }

    @Test fun thePlacesAtTheHomeHeight() {
        assertEquals(638f, slotHeight(GrSlot.LEFT_TOP, 948f, pm = false), eps)
        assertEquals(562f, slotHeight(GrSlot.RIGHT_TOP, 948f, pm = true), eps)
        assertEquals(524f, slotHeight(GrSlot.CENTRE_BOTTOM, 948f, pm = false), eps)
        assertEquals(404f, slotHeight(GrSlot.CENTRE_TOP, 948f, pm = true), eps)
        assertEquals(290f, slotHeight(GrSlot.LEFT_BOTTOM, 948f, pm = false), eps)
        assertEquals(366f, slotHeight(GrSlot.RIGHT_BOTTOM, 948f, pm = true), eps)
    }

    @Test fun eachBlockAtHomeIsItsOwnSize() {
        // the Graphite home's places give every block its own look with no extra
        assertEquals(SlotFit(compact = false, extra = 0f), slotFit(GrBlock.RANGE, GrSlot.LEFT_TOP, 948f, pm = false))
        assertEquals(SlotFit(compact = true, extra = 0f), slotFit(GrBlock.MEDIA, GrSlot.RIGHT_TOP, 948f, pm = true))
        assertEquals(SlotFit(compact = false, extra = 0f), slotFit(GrBlock.ENERGY, GrSlot.CENTRE_BOTTOM, 948f, pm = false))
        assertEquals(SlotFit(compact = true, extra = 0f), slotFit(GrBlock.TRIP, GrSlot.RIGHT_BOTTOM, 948f, pm = false))
        assertEquals(SlotFit(compact = false, extra = 0f), slotFit(GrBlock.TRIP, GrSlot.RIGHT_BOTTOM, 948f, pm = true))
    }

    @Test fun aSwappedBlockTakesTheLookThatFits() {
        // range in the centre's lower place (524): the compact look (562) and no extra, never a negative one
        assertEquals(SlotFit(compact = true, extra = 0f), slotFit(GrBlock.RANGE, GrSlot.CENTRE_BOTTOM, 948f, pm = false))
        // the trips' chart in a side column's top place grows by the difference
        assertEquals(SlotFit(compact = false, extra = 114f), slotFit(GrBlock.ENERGY, GrSlot.LEFT_TOP, 948f, pm = false))
        // the current trip in the centre's upper place (404) is the tall one
        assertFalse(slotFit(GrBlock.TRIP, GrSlot.CENTRE_TOP, 948f, pm = false).compact)
    }

    @Test fun aTallerTileSharesTheRoomBetweenTheRows() {
        // 100 mockup px over the home's row: half to the low places, half to the tall ones (owner 2026-12-10)
        assertEquals(340f, slotHeight(GrSlot.LEFT_BOTTOM, 1048f, pm = false), eps)
        assertEquals(454f, slotHeight(GrSlot.CENTRE_TOP, 1048f, pm = false), eps)
        assertEquals(50f, slotFit(GrBlock.RANGE, GrSlot.LEFT_TOP, 1048f, pm = false).extra, eps)
        assertEquals(50f, slotFit(GrBlock.ENERGY, GrSlot.CENTRE_BOTTOM, 1048f, pm = false).extra, eps)
        val r = slotFit(GrBlock.RANGE, GrSlot.CENTRE_BOTTOM, 1048f, pm = false) // 574: compact, 12 over 562
        assertTrue(r.compact)
        assertEquals(12f, r.extra, eps)
        // at the home's height or below nothing moves
        assertEquals(290f, slotHeight(GrSlot.LEFT_BOTTOM, 948f, pm = false), eps)
    }

    @Test fun theWeatherKeepsTheHomesArrangementWhenTheRowWidens() {
        // by the place's width on the home, not the widened one: the centre's upper place is always the full face
        assertEquals(WxArrangement.FULL, weatherArrangement(GrSlot.CENTRE_TOP, 948f, pm = false))
        assertEquals(WxArrangement.WIDE, weatherArrangement(GrSlot.LEFT_BOTTOM, 948f, pm = false)) // 805 x 290
        assertEquals(WxArrangement.FULL, weatherArrangement(GrSlot.RIGHT_BOTTOM, 948f, pm = true)) // 805 x 366
    }
}
