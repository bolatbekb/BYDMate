package com.bydmate.app.ui.home.bricks

import androidx.compose.ui.unit.sp
import com.bydmate.app.ui.home.graphite.GrFont
import com.bydmate.app.ui.skin.CornerStyle
import com.bydmate.app.ui.skin.SkinCorners
import com.bydmate.app.ui.skin.SkinFont
import com.bydmate.app.ui.skin.SkinFonts
import com.bydmate.app.ui.skin.SkinKit
import com.bydmate.app.ui.skin.graphiteKit
import com.bydmate.app.ui.skin.skinShapes
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

class BrickSkinTest {
    private val classic = brickSkin(SkinKit())
    private val inter = brickSkin(graphiteKit(GrFont.INTER))
    private val dilink = brickSkin(graphiteKit(GrFont.DILINK))

    @Test fun classicKeepsTheSystemFontEverywhere() {
        assertEquals(SkinFont.SYSTEM, brickNumberFont(classic, "85%", 60.sp))
        assertEquals(SkinFont.SYSTEM, classic.text)
    }

    @Test fun graphiteInterDrawsValuesInInter() {
        assertEquals(SkinFont.INTER, inter.text)
        assertEquals(SkinFont.INTER, brickNumberFont(inter, "85%", 60.sp))
        assertEquals(SkinFont.INTER, brickNumberFont(inter, "12", 14.sp))
    }

    @Test fun graphiteDilinkTakesRajdhaniForBigNumbersOnly() {
        assertEquals(SkinFont.SYSTEM, dilink.text)
        assertEquals(SkinFont.RAJDHANI, brickNumberFont(dilink, "85%", 40.sp))
        assertEquals(SkinFont.RAJDHANI, brickNumberFont(dilink, "320 км", 40.sp)) // the number decides, not the unit
        assertEquals(SkinFont.SYSTEM, brickNumberFont(dilink, "85%", 14.sp)) // too small for Rajdhani
        assertEquals(SkinFont.SYSTEM, brickNumberFont(dilink, "Вкл", 40.sp)) // a word is text
    }

    private val graphiteInter = brickSkin(graphiteKit(GrFont.INTER), graphite = true)
    private val graphiteDilink = brickSkin(graphiteKit(GrFont.DILINK), graphite = true)

    @Test fun classicWeights() {
        assertEquals(FontWeight.Bold, brickValueWeight(classic, SkinFont.SYSTEM, true))
        assertEquals(FontWeight.SemiBold, brickValueWeight(classic, SkinFont.SYSTEM, false))
    }

    @Test fun graphiteNumeralsAreLight() {
        assertEquals(FontWeight.Light, brickValueWeight(graphiteInter, SkinFont.INTER, true))
        assertEquals(FontWeight.Normal, brickValueWeight(graphiteInter, SkinFont.INTER, false))
    }

    @Test fun dilinkWordsMatchRajdhani() {
        assertEquals(FontWeight.Medium, brickValueWeight(graphiteDilink, SkinFont.SYSTEM, true))
        assertEquals(FontWeight.Medium, brickValueWeight(graphiteDilink, SkinFont.RAJDHANI, false))
    }

    @Test fun cornersFollowTheSkin() {
        val kit = SkinKit(fonts = SkinFonts(SkinFont.EXO2), corners = SkinCorners(CornerStyle.CUT, 2f))
        val skin = brickSkin(kit)
        assertEquals(skinShapes(kit.corners).medium, skin.card)
        assertEquals(skinShapes(kit.corners).small, skin.key)
        assertEquals(SkinFont.EXO2, skin.text)
    }
}
