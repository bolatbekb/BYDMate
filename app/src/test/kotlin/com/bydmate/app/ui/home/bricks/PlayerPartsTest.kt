package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.BrickSize
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerPartsTest {
    @Test fun partsBySize() {
        assertEquals(PlayerParts(art = false, skip = false, artist = false, progress = false, source = false), playerParts(BrickSize.S))
        assertEquals(PlayerParts(art = true, skip = true, artist = true, progress = false, source = false), playerParts(BrickSize.M))
        assertEquals(PlayerParts(art = true, skip = true, artist = true, progress = true, source = true), playerParts(BrickSize.L))
    }

    @Test fun fourByTwoPartsLikeS() = assertEquals(playerParts(BrickSize.S), playerParts(BrickSize.C4x2))
    @Test fun partsOfNewSizes() {
        assertEquals(PlayerParts(false, false, false, false, false, false), playerParts(BrickSize.C2x1))
        assertEquals(PlayerParts(false, true, false, false, false, false), playerParts(BrickSize.C3x1))
        assertEquals(PlayerParts(true, true, true, false, false, true), playerParts(BrickSize.C3x3))
        assertEquals(PlayerParts(true, true, true, true, false, true), playerParts(BrickSize.C3x4))
        assertEquals(PlayerParts(true, true, true, true, false, false), playerParts(BrickSize.C4x4))
        assertEquals(playerParts(BrickSize.C2x1), playerParts(BrickSize.C1x1))
    }
}
