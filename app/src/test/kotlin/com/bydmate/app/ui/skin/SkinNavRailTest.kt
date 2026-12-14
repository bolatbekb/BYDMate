package com.bydmate.app.ui.skin

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/** The side rail is a card like the tiles (owner 2026-12-14): its container follows the scheme's card style. */
class SkinNavRailTest {
    private val fill = Color(0xFF102030)

    @Test fun aSchemeWithThePlainCardKeepsTheRailFill() {
        assertEquals(fill, railContainer(CardLook.MATERIAL, fill, layered = false))
    }

    @Test fun aSeeThroughCardStyleMakesTheRailSeeThroughAlike() {
        assertEquals(fill.copy(alpha = GLASS_ALPHA), railContainer(CardLook(containerAlpha = GLASS_ALPHA), fill, layered = false))
    }

    @Test fun aBorderOnlyStyleLeavesTheRailItsBorderOnly() {
        assertEquals(fill.copy(alpha = 0f), railContainer(CardLook(containerAlpha = 0f), fill, layered = false))
    }

    // «Оформление» on: the material layer draws the rail's own colour, the container under it stays empty
    @Test fun aMaterialLayerFillsTheRailInstead() {
        assertEquals(Color.Transparent, railContainer(CardLook.MATERIAL, fill, layered = true))
    }
}
