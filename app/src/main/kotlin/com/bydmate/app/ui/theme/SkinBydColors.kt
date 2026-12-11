package com.bydmate.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

// fork-local. The one adapter between the fork's colour schemes («Цвета приложения», [Skins]) and the author's colour
// sets since 5.0.0 ([BydColors] provided as LocalBydColors). Classic is the author's own look, so it keeps the author's
// day/night pair; every other scheme is the fork's own and stays itself whatever the day/night switch says (owner,
// 2026-12-11, variant «а»).

/** The colour set [BYDMateTheme] provides for [skin]: Classic → the author's dark or light set; others → the scheme's. */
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
internal fun SkinPalette.toBydColors(): BydColors = BydColors(
    isLight = false,
    navyDark = navyDark,
    navyDeep = navyDeep,
    navyMid = navyMid,
    cardSurface = cardSurface,
    cardSurfaceElevated = cardSurfaceElevated,
    cardBorder = cardBorder,
    divider = lerp(cardSurface, cardBorder, DIVIDER_SHARE),
    barTrack = navyMid,
    accentGreen = accentGreen,
    accentGreenBg = accentGreen.copy(alpha = ACCENT_BG_ALPHA),
    accentGreenBorder = accentGreen.copy(alpha = ACCENT_BORDER_ALPHA),
    onAccent = navyDark,
    accentBlue = accentBlue,
    accentBlueBg = accentBlue.copy(alpha = BLUE_BG_ALPHA),
    accentOrange = accentOrange,
    accentTeal = accentTeal,
    textPrimary = textPrimary,
    textSecondary = textSecondary,
    textMuted = textMuted,
    socGreen = accentGreen,
    socYellow = socYellow,
    socYellowBg = socYellow.copy(alpha = WARN_BG_ALPHA),
    socYellowBorder = socYellow.copy(alpha = WARN_BORDER_ALPHA),
    socRed = socRed,
    socRedBg = socRed.copy(alpha = DANGER_BG_ALPHA),
    socRedBorder = socRed.copy(alpha = DANGER_BORDER_ALPHA),
    onDanger = navyDark,
    consumptionGood = socGreen,
    consumptionMid = socYellow,
    consumptionBad = socRed,
    chartGrid = chartGrid,
    navBarBackground = navBarBackground,
    navIndicator = navIndicator,
    navInactive = textMuted,
    scrim = Color.Black.copy(alpha = SCRIM_ALPHA),
)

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

// The author's dark set: 0x21/0x59 on the green accent, 0x24 on blue, 0x24/0x6B on yellow, 0x26/0x73 on red.
private const val ACCENT_BG_ALPHA = 0x21 / 255f
private const val ACCENT_BORDER_ALPHA = 0x59 / 255f
private const val BLUE_BG_ALPHA = 0x24 / 255f
private const val WARN_BG_ALPHA = 0x24 / 255f
private const val WARN_BORDER_ALPHA = 0x6B / 255f
private const val DANGER_BG_ALPHA = 0x26 / 255f
private const val DANGER_BORDER_ALPHA = 0x73 / 255f
private const val SCRIM_ALPHA = 0xB8 / 255f
private const val DIVIDER_SHARE = 0.8f
