package com.bydmate.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.bydmate.app.ui.skin.isLight

// fork-local. The one adapter between the fork's colour schemes ([Skins]) and the author's colour sets since 5.0.0
// ([BydColors] provided as LocalBydColors). The author's theme switch picks the scheme (owner, 2026-12-11): «Цвета
// приложения» by night, the light theme's choice by day ([SkinState.schemeFor]); Classic is the author's own look, so it
// gives the author's dark or light set as is.

/** The colour set [BYDMateTheme] provides for [skin] in a [dark] or light theme. */
fun skinBydColors(skin: Skin, dark: Boolean): BydColors = when {
    skin.id != Skins.CLASSIC.id -> skin.palette.toBydColors()
    dark -> DarkBydColors
    else -> LightBydColors
}

/** Classic by day: the author's light set as a fork palette, so the fork's own screens follow it too. */
internal val ClassicLightPalette: SkinPalette by lazy { LightBydColors.toSkinPalette() }

/**
 * A fork scheme as the author's colour set. The tokens the fork palette has map one to one (the SOC gauge follows the
 * scheme accent, consumption keeps the traffic light, as before 5.0.0); the rest are derived the way the author's dark
 * set derives them: tinted backgrounds and borders from the accent at the author's alphas, text on an accent in the
 * page colour, the divider between card and border, the inactive tab in the muted text colour.
 */
internal fun SkinPalette.toBydColors(): BydColors {
    val light = isLight
    val a = if (light) LIGHT_ALPHAS else DARK_ALPHAS
    return BydColors(
        isLight = light,
        navyDark = navyDark,
        navyDeep = navyDeep,
        navyMid = navyMid,
        cardSurface = cardSurface,
        cardSurfaceElevated = cardSurfaceElevated,
        cardBorder = cardBorder,
        divider = lerp(cardSurface, cardBorder, if (light) LIGHT_DIVIDER_SHARE else DIVIDER_SHARE),
        barTrack = navyMid,
        accentGreen = accentGreen,
        accentGreenBg = accentGreen.copy(alpha = a.accentBg),
        accentGreenBorder = accentGreen.copy(alpha = a.accentBorder),
        onAccent = if (light) Color.White else navyDark,
        accentBlue = accentBlue,
        accentBlueBg = accentBlue.copy(alpha = a.blueBg),
        accentOrange = accentOrange,
        accentTeal = accentTeal,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        socGreen = accentGreen,
        socYellow = socYellow,
        socYellowBg = socYellow.copy(alpha = a.warnBg),
        socYellowBorder = socYellow.copy(alpha = a.warnBorder),
        socRed = socRed,
        socRedBg = socRed.copy(alpha = a.dangerBg),
        socRedBorder = socRed.copy(alpha = a.dangerBorder),
        onDanger = if (light) Color.White else navyDark,
        consumptionGood = socGreen,
        consumptionMid = socYellow,
        consumptionBad = socRed,
        chartGrid = chartGrid,
        navBarBackground = navBarBackground,
        navIndicator = navIndicator,
        navInactive = textMuted,
        scrim = if (light) textPrimary.copy(alpha = a.scrim) else Color.Black.copy(alpha = a.scrim),
    )
}

/** The author's colour set as a fork palette (Classic by day). */
internal fun BydColors.toSkinPalette(): SkinPalette = SkinPalette(
    navyDark = navyDark,
    navyDeep = navyDeep,
    navyMid = navyMid,
    cardSurface = cardSurface,
    cardSurfaceElevated = cardSurfaceElevated,
    cardBorder = cardBorder,
    accentGreen = accentGreen,
    accentBlue = accentBlue,
    accentOrange = accentOrange,
    accentTeal = accentTeal,
    textPrimary = textPrimary,
    textSecondary = textSecondary,
    textMuted = textMuted,
    chartGrid = chartGrid,
    navBarBackground = navBarBackground,
    navIndicator = navIndicator,
    socGreen = consumptionGood,
    socYellow = socYellow,
    socRed = socRed,
)

/** The alphas of the tinted backgrounds, borders and the scrim, as in the author's dark and light sets. */
@Suppress("LongParameterList") // one alpha per tinted token of the author's sets
private class Alphas(
    val accentBg: Float, val accentBorder: Float, val blueBg: Float,
    val warnBg: Float, val warnBorder: Float, val dangerBg: Float, val dangerBorder: Float, val scrim: Float,
)

// The author's dark set: 0x21/0x59 on the green accent, 0x24 on blue, 0x24/0x6B on yellow, 0x26/0x73 on red, 0xB8 scrim.
private val DARK_ALPHAS = Alphas(
    0x21 / 255f, 0x59 / 255f, 0x24 / 255f, 0x24 / 255f, 0x6B / 255f, 0x26 / 255f, 0x73 / 255f, 0xB8 / 255f,
)

// The author's light set: 0x1C/0x59 on the green accent, 0x1A on blue, 0x1C/0x61 on yellow and red, 0x85 scrim.
private val LIGHT_ALPHAS = Alphas(
    0x1C / 255f, 0x59 / 255f, 0x1A / 255f, 0x1C / 255f, 0x61 / 255f, 0x1C / 255f, 0x61 / 255f, 0x85 / 255f,
)

private const val DIVIDER_SHARE = 0.8f
private const val LIGHT_DIVIDER_SHARE = 0.5f
