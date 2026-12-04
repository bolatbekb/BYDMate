package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.BrickSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerPartsTest {
    @Test fun layoutBySize() {
        assertEquals(PlayerLayout.MINI, playerLayout(BrickSize.C1x1))
        assertEquals(PlayerLayout.MINI, playerLayout(BrickSize.C2x1))
        assertEquals(PlayerLayout.MINI, playerLayout(BrickSize.C3x1))
        assertEquals(PlayerLayout.COMPACT, playerLayout(BrickSize.S))
        assertEquals(PlayerLayout.COMPACT, playerLayout(BrickSize.C4x2))
        assertEquals(PlayerLayout.FULL, playerLayout(BrickSize.C3x3))
        assertEquals(PlayerLayout.FULL, playerLayout(BrickSize.M))
        assertEquals(PlayerLayout.FULL, playerLayout(BrickSize.C3x4))
        assertEquals(PlayerLayout.FULL, playerLayout(BrickSize.C4x4))
        assertEquals(PlayerLayout.FULL, playerLayout(BrickSize.L))
    }

    @Test fun fullParts() {
        // M (4×3) gets the progress bar (owner); 3×3 is stacked without a source line.
        assertEquals(PlayerParts(artist = true, progress = true, source = true), playerParts(BrickSize.M))
        assertEquals(PlayerParts(artist = true, progress = false, source = false, stacked = true), playerParts(BrickSize.C3x3))
        assertEquals(PlayerParts(artist = true, progress = true, source = true, stacked = true), playerParts(BrickSize.C3x4))
        assertEquals(PlayerParts(artist = true, progress = true, source = true), playerParts(BrickSize.C4x4))
        assertEquals(PlayerParts(artist = true, progress = true, source = true), playerParts(BrickSize.L))
    }

    @Test fun mAndUpHaveProgress() {
        assertTrue(playerParts(BrickSize.M).progress)
        assertTrue(playerParts(BrickSize.L).progress)
    }
}
