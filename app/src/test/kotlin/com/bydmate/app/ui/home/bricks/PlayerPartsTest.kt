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
}
