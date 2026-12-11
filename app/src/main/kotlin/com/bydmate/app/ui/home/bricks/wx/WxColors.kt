@file:Suppress("MatchingDeclarationName") // the mockup colours: WxGlow plus the mood and chip colour functions

package com.bydmate.app.ui.home.bricks.wx

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.bydmate.app.ui.skin.isLight
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.WxAlert
import com.bydmate.bricks.WxMood

/** One radial glow of the card: [color] at [alpha] in the centre; [right] is the top-right one, else top-left. */
data class WxGlow(val color: Color, val alpha: Float, val right: Boolean)

private val SUN_GLOW = WxGlow(Color(255, 170, 40), 0.28f, right = false)
private val PARTLY_GLOW = WxGlow(Color(255, 196, 90), 0.18f, right = false)
private val SKY_GLOW = WxGlow(Color(120, 170, 255), 0.10f, right = true)
private val RAIN_GLOW = WxGlow(Color(70, 150, 255), 0.24f, right = false)
private val STORM_GLOW = WxGlow(Color(150, 110, 255), 0.26f, right = false)
private val SNOW_GLOW = WxGlow(Color(140, 210, 255), 0.22f, right = false)
private val NIGHT_GLOW = WxGlow(Color(120, 130, 255), 0.24f, right = false)

/**
 * The glows of a mood (spec «Цвета по состоянию»): the mockups' ones; overcast and fog take the partly-cloudy
 * blue glow (top right, as in that mockup), a cloudy night the clear night's without stars, no data none.
 */
fun moodGlow(m: WxMood): List<WxGlow> = when (m) {
    WxMood.SUN -> listOf(SUN_GLOW)
    WxMood.PARTLY_DAY -> listOf(PARTLY_GLOW, SKY_GLOW)
    WxMood.OVERCAST -> listOf(SKY_GLOW)
    WxMood.RAIN -> listOf(RAIN_GLOW)
    WxMood.STORM -> listOf(STORM_GLOW)
    WxMood.SNOW -> listOf(SNOW_GLOW)
    WxMood.CLEAR_NIGHT, WxMood.CLOUDY_NIGHT -> listOf(NIGHT_GLOW)
    WxMood.NONE -> emptyList()
}

/** Whether the card's sky has the mockup's stars: the clear night only. */
fun moodStars(m: WxMood): Boolean = m == WxMood.CLEAR_NIGHT

/** The header dot of a mood; on a light card a deeper shade of it, so it shows. */
fun moodDot(m: WxMood): Color = moodDotOnDark(m).let { if (wxLight) lerp(it, Color.Black, LIGHT_INK_DEEPEN) else it }

private fun moodDotOnDark(m: WxMood): Color = when (m) {
    WxMood.SUN -> Color(0xFFFFB22E)
    WxMood.PARTLY_DAY -> Color(0xFFFFC85A)
    WxMood.OVERCAST -> Color(0xFFC9CFD8)
    WxMood.RAIN -> Color(0xFF4DA3FF)
    WxMood.STORM -> Color(0xFFA48CFF)
    WxMood.SNOW -> Color(0xFF8FDCFF)
    WxMood.CLEAR_NIGHT, WxMood.CLOUDY_NIGHT -> Color(0xFF9CA8FF)
    WxMood.NONE -> WX_MUTED
}

/** The chip's background and text colours (spec «Плашка»); on a light card a deeper text and a dark veil. */
fun alertColors(a: WxAlert): Pair<Color, Color> {
    val (bg, fg) = alertColorsOnDark(a)
    if (!wxLight) return bg to fg
    return (if (a is WxAlert.Gusts) wxVeil(GUSTS_VEIL) else bg) to lerp(fg, Color.Black, LIGHT_CHIP_DEEPEN)
}

private fun alertColorsOnDark(a: WxAlert): Pair<Color, Color> = when (a) {
    is WxAlert.Storm -> Color(255, 120, 72).copy(alpha = 0.16f) to Color(0xFFFFA47E)
    WxAlert.Ice, is WxAlert.Uv -> Color(255, 178, 46).copy(alpha = 0.14f) to Color(0xFFFFC266)
    WxAlert.Frost -> Color(110, 210, 255).copy(alpha = 0.13f) to Color(0xFF92DDFF)
    is WxAlert.Precip -> Color(77, 163, 255).copy(alpha = 0.15f) to Color(0xFF8CC4FF)
    is WxAlert.Gusts -> Color.White.copy(alpha = 0.07f) to Color(0xFFC9CFD8)
}

/**
 * The mockups' text colours: the title, the big temperature, the condition and panel, «Сейчас», the muted lines. They
 * were drawn for a dark card; on a light scheme's card the scheme's own ink takes their place (2026-12-11). Getters: a
 * read inside composition follows a scheme or day/night switch.
 */
internal val WX_TITLE: Color get() = if (wxLight) SkinState.palette.textPrimary else Color(0xFFF2F4F7)
internal val WX_TEMP: Color get() = if (wxLight) SkinState.palette.textPrimary else Color(0xFFFFFFFF)
internal val WX_TEXT: Color get() = if (wxLight) SkinState.palette.textPrimary else Color(0xFFE6E9EE)
internal val WX_NOW_LABEL: Color get() = if (wxLight) SkinState.palette.textSecondary else Color(0xFFB4BAC4)
internal val WX_MUTED: Color get() = if (wxLight) SkinState.palette.textMuted else Color(0xFF8E95A1)
internal val WX_MAX_ARROW: Color get() = if (wxLight) SkinState.palette.accentOrange else Color(0xFFFF9F6B)
internal val WX_MIN_ARROW: Color get() = if (wxLight) SkinState.palette.accentBlue else Color(0xFF7DB8FF)

/** Whether the weather card is light: a light scheme's palette is in effect. */
internal val wxLight: Boolean get() = SkinState.palette.isLight

/**
 * The faint panel fill or hairline over the card at [alpha]: white over a dark card (the mockups), black over a light
 * one, a little stronger there so it still shows.
 */
internal fun wxVeil(alpha: Float): Color =
    if (wxLight) Color.Black.copy(alpha = alpha * LIGHT_VEIL_BOOST) else Color.White.copy(alpha = alpha)

private const val LIGHT_INK_DEEPEN = 0.3f
private const val LIGHT_CHIP_DEEPEN = 0.45f
private const val LIGHT_VEIL_BOOST = 1.2f
private const val GUSTS_VEIL = 0.07f
