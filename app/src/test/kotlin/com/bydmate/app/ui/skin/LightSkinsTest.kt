package com.bydmate.app.ui.skin

import android.content.Context
import androidx.compose.ui.graphics.luminance
import com.bydmate.app.ui.graphite.GrFont
import com.bydmate.app.ui.theme.ClassicLightPalette
import com.bydmate.app.ui.theme.DarkBydColors
import com.bydmate.app.ui.theme.LightBydColors
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.app.ui.theme.Skins
import com.bydmate.app.ui.theme.live
import com.bydmate.app.ui.theme.skinBydColors
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The light schemes Porcelain, Ivory, Aluminium (owner 2026-12-09 draft; 2026-12-11: the colours of the author's light
 * theme, next to Classic). «Цвета приложения» stays the dark theme's choice.
 */
class LightSkinsTest {
    private val ctx = mockk<Context>(relaxed = true)

    @After fun reset() {
        SkinState.select(ctx, Skins.CLASSIC)
        SkinState.selectLight(ctx, Skins.CLASSIC)
        SkinState.dark = true
        AppLook.selectFont(ctx, GrFont.SKIN)
    }

    @Test fun theLightChoicesAreClassicAndTheThreeLightOnes() {
        assertEquals(listOf("classic", "porcelain", "ivory", "aluminium"), Skins.LIGHT.map { it.id })
        assertEquals(listOf("Porcelain", "Ivory", "Aluminium"), LIGHT_SKINS.map { it.title })
        LIGHT_SKINS.forEach { assertTrue(it.id, it.palette.isLight) }
        LIGHT_SKINS.forEach { assertFalse("${it.id} is not a Graphite scheme", it.isGraphite) }
        Skins.ALL.forEach { assertFalse("${it.id}: the dark theme's choices are all dark", it.palette.isLight) }
        assertEquals(Skins.CLASSIC, Skins.byLightId("porcelain_gone"))
    }

    @Test fun theThemeSwitchPicksTheScheme() {
        val porcelain = LIGHT_SKINS.first()
        SkinState.select(ctx, Skins.COCKPIT)
        SkinState.selectLight(ctx, porcelain)
        SkinState.dark = true
        assertEquals(Skins.COCKPIT.palette, SkinState.palette)
        SkinState.dark = false
        assertEquals(porcelain.palette, SkinState.palette)
        assertEquals(porcelain.grPalette, SkinState.grPalette)
        assertTrue(skinBydColors(porcelain, dark = false).isLight)
        SkinState.selectLight(ctx, Skins.CLASSIC)
        assertEquals(ClassicLightPalette, SkinState.palette)
        assertEquals(LightBydColors, skinBydColors(SkinState.schemeFor(dark = false), dark = false))
        assertEquals(DarkBydColors, skinBydColors(Skins.CLASSIC, dark = true))
    }

    @Test fun textReadsOnTheirCards() {
        LIGHT_SKINS.forEach { s ->
            val p = s.palette
            assertTrue("${s.id} text", p.cardSurface.luminance() - p.textPrimary.luminance() > 0.6f)
            assertTrue("${s.id} secondary", p.cardSurface.luminance() - p.textSecondary.luminance() > 0.3f)
            assertTrue("${s.id} muted lighter than secondary", p.textMuted.luminance() > p.textSecondary.luminance())
        }
    }

    @Test fun theGraphitePaletteIsLightToo() {
        LIGHT_SKINS.forEach { s ->
            val g = s.grPalette
            assertEquals(s.id, s.palette.navyDark, g.bg)
            assertEquals(s.id, s.palette.textPrimary, g.textPrimary)
            // the Play key's icon is drawn in the background colour: the key itself must be dark
            assertTrue("${s.id} play key", g.playTop.luminance() < 0.2f && g.bg.luminance() > 0.5f)
        }
    }

    @Test fun theTypeWorksOnThem() {
        SkinState.dark = false
        LIGHT_SKINS.forEach { s ->
            SkinState.selectLight(ctx, s)
            AppLook.selectFont(ctx, GrFont.DILINK)
            assertEquals(s.id, graphiteFonts(GrFont.DILINK), SkinState.current.kit.fonts)
            AppLook.selectFont(ctx, GrFont.SKIN)
            assertEquals(s.id, s, s.live())
        }
    }

    /** 2026-12-12: the cards read clean — flat, lighter than the background, a faint shadow, no grey cloud. */
    @Test fun theCardsAreCleanAndFlat() {
        LIGHT_SKINS.forEach { s ->
            val g = s.grPalette
            assertEquals("${s.id} flat card", g.cardTop, g.cardBottom)
            assertTrue("${s.id} card lighter than the background", g.cardTop.luminance() > g.bg.luminance())
            assertTrue("${s.id} near-white card", g.cardTop.luminance() > 0.93f)
            assertTrue("${s.id} faint shadow", g.cardOuterGlow.alpha <= 0.1f)
            val p = s.palette
            assertTrue("${s.id} strip shows on the card", p.navyDeep.luminance() < p.cardSurface.luminance())
        }
    }
}
