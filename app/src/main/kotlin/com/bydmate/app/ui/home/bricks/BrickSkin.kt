package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.bydmate.app.ui.home.common.fs
import com.bydmate.app.ui.skin.RAJDHANI_MAX_WEIGHT
import com.bydmate.app.ui.skin.SkinFont
import com.bydmate.app.ui.skin.SkinKit
import com.bydmate.app.ui.skin.family
import com.bydmate.app.ui.skin.forNumber
import com.bydmate.app.ui.skin.isNumericOnly
import com.bydmate.app.ui.skin.numberFallback
import com.bydmate.app.ui.skin.skinShapes
import com.bydmate.app.ui.skin.withTnum

/*
 * The skin on the bricks. BricksHome reads the skin in effect once (SkinState.current: for «Graphite»
 * the Graphite home's font as well) and provides it here; the bricks take their fonts and card
 * corners from it, their colours from SkinState.palette and their card from the skin's Card.
 */

/**
 * What the bricks take from the skin's kit: [text] the font of every word, [numeric] the font of the
 * values (null: the text font), [card] the corners of a brick's card and [key] those of a key in it.
 */
@Immutable
internal data class BrickSkin(
    val text: SkinFont,
    val numeric: SkinFont?,
    val card: CornerBasedShape,
    val key: CornerBasedShape,
    val graphite: Boolean = false,
)

/** The bricks' skin of [kit]: its fonts, and its corners for the author's 12 dp card and 8 dp key. */
internal fun brickSkin(kit: SkinKit, graphite: Boolean = false): BrickSkin {
    val shapes = skinShapes(kit.corners)
    return BrickSkin(kit.fonts.text, kit.fonts.numeric, shapes.medium, shapes.small, graphite)
}

/** The skin of the bricks around this point; BricksHome provides the one in effect. */
internal val LocalBrickSkin = staticCompositionLocalOf {
    BrickSkin(SkinFont.SYSTEM, null, RoundedCornerShape(12.dp), RoundedCornerShape(8.dp))
}

/** Words on a brick (titles, labels, units, states, names) in the skin's text font. */
@Composable
internal fun brickText(color: Color, weight: FontWeight, letterSpacing: TextUnit = TextUnit.Unspecified): TextStyle =
    TextStyle(
        color = color,
        fontWeight = weight,
        fontFamily = LocalBrickSkin.current.text.family(),
        letterSpacing = letterSpacing,
    )

/**
 * A value of [text] fitted from [maxSize] (FitText units, mockup px) down, in the font
 * [brickNumberFont] picks; the digits are tabular in every font. Rajdhani has one file, Medium, so a
 * value it draws is Medium, as on the Graphite home (grStyle).
 */
@Composable
internal fun brickNumber(
    text: CharSequence,
    maxSize: Float,
    color: Color,
    hero: Boolean,
    letterSpacing: TextUnit = TextUnit.Unspecified,
): TextStyle {
    val skin = LocalBrickSkin.current
    val font = brickNumberFont(skin, text, fs(maxSize))
    return TextStyle(
        color = color,
        fontWeight = brickValueWeight(skin, font, hero),
        fontFamily = font.family(),
        letterSpacing = letterSpacing,
    ).withTnum()
}

/**
 * The font of a value [text] drawn at most [size]: the skin's numeric font when its number (the
 * part before a unit, splitValue) has no letters, else the text font; a unit's letters a numeric
 * font has not got are drawn by the system's fallback. Rajdhani draws big numerals only (the skin
 * Text's rule, at its Medium weight), a smaller value takes the text font.
 */
internal fun brickNumberFont(skin: BrickSkin, text: CharSequence, size: TextUnit): SkinFont {
    val numeric = skin.numeric ?: return skin.text
    if (!isNumericOnly(splitValue(text.toString()).first)) return skin.text
    return numeric.forNumber(size, RAJDHANI_MAX_WEIGHT, numberFallback(skin.text))
}

/**
 * The weight of a value drawn in [font]: Rajdhani has one file (Medium), and the words and small
 * numbers of a Rajdhani skin match it; Graphite's numerals are light (300 big, 400 small); else bold.
 */
internal fun brickValueWeight(skin: BrickSkin, font: SkinFont, hero: Boolean): FontWeight = when {
    font == SkinFont.RAJDHANI -> RAJDHANI_MAX_WEIGHT
    skin.numeric == SkinFont.RAJDHANI -> RAJDHANI_MAX_WEIGHT
    skin.graphite -> if (hero) FontWeight.Light else FontWeight.Normal
    else -> if (hero) FontWeight.Bold else FontWeight.SemiBold
}
