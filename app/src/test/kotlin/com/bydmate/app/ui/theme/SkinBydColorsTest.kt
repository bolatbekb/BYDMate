package com.bydmate.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** fork: the one adapter from the fork's colour schemes to the author's colour sets (5.0.0, owner variant «а»). */
class SkinBydColorsTest {

    @Test fun classicKeepsTheAuthorsDayAndNight() {
        assertEquals(DarkBydColors, skinBydColors(Skins.CLASSIC, dark = true))
        assertEquals(LightBydColors, skinBydColors(Skins.CLASSIC, dark = false))
    }

    @Test fun aForkSchemeStaysItselfByDayAndNight() {
        val night = skinBydColors(Skins.COCKPIT, dark = true)
        assertEquals(night, skinBydColors(Skins.COCKPIT, dark = false))
        assertFalse(night.isLight)
        val p = Skins.COCKPIT.palette
        assertEquals(p.navyDark, night.navyDark)
        assertEquals(p.cardSurface, night.cardSurface)
        assertEquals(p.textPrimary, night.textPrimary)
        assertEquals("the SOC gauge follows the accent", p.accentGreen, night.socGreen)
        assertEquals("consumption keeps the traffic light", p.socGreen, night.consumptionGood)
        assertEquals(p.accentGreen.copy(alpha = DarkBydColors.accentGreenBg.alpha), night.accentGreenBg)
    }

    @Test fun classicPaletteMatchesTheAuthorsDarkSet() {
        val p = Skins.CLASSIC.palette
        assertEquals(DarkBydColors.navyDark, p.navyDark)
        assertEquals(DarkBydColors.cardSurface, p.cardSurface)
        assertEquals(DarkBydColors.accentGreen, p.accentGreen)
        assertEquals(DarkBydColors.textPrimary, p.textPrimary)
    }

    @Test fun classicByDayGivesTheForkTokensTheLightSet() {
        val before = SkinState.dark
        try {
            SkinState.dark = false
            assertEquals(LightBydColors.navyDark, NavyDark)
            assertEquals(LightBydColors.textPrimary, TextPrimary)
            SkinState.dark = true
            assertEquals(DarkBydColors.navyDark, NavyDark)
        } finally {
            SkinState.dark = before
        }
    }
}
