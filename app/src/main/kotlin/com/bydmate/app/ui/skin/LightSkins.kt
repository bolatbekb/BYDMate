package com.bydmate.app.ui.skin

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.bydmate.app.ui.graphite.GrDark
import com.bydmate.app.ui.graphite.GrPalette
import com.bydmate.app.ui.graphite.PhotoLook
import com.bydmate.app.ui.theme.Skin
import com.bydmate.app.ui.theme.SkinPalette
import com.bydmate.app.ui.theme.SkinState

// fork-local: the light colour schemes — Porcelain, Ivory, Aluminium (owner, 2026-12-09 draft; 2026-12-11: the colours of
// the author's light theme; 2026-12-12: cleaner — white flat cards, lighter backgrounds, a short soft shadow). Each is an app skin with its own Graphite palette, so the «Graphite» brick, the cluster and
// the Graphite cards read light tokens, not ones derived for a dark scheme.

/** A light scheme's colours, as named in the mockup. */
private data class LightTokens(
    val bg: Long, val card: Long, val stroke: Long, val text: Long, val text2: Long, val text3: Long,
    val teal: Long, val tealLight: Long, val orange: Long, val red: Long, val blue: Long, val green: Long,
    val raised: Long, val sunken: Long, val track: Long, val nav: Long, val navActive: Long, val shadow: Long,
    val shadowAlpha: Float,
)

private val PORCELAIN = LightTokens(
    bg = 0xFFEEF1F4, card = 0xFFFFFFFF, stroke = 0xFFE1E6EC, text = 0xFF18212C, text2 = 0xFF5A6575, text3 = 0xFF6B7686,
    teal = 0xFF0A8170, tealLight = 0xFF0A8373, orange = 0xFFB35200, red = 0xFFC62828, blue = 0xFF1F62C2,
    green = 0xFF1D8044, raised = 0xFFFFFFFF, sunken = 0xFFEAEEF2, track = 0xFFE4E9EF,
    nav = 0xFFFAFBFC, navActive = 0xFFC6EBE3, shadow = 0xFF1E2A3A, shadowAlpha = 0.07f,
)

private val IVORY = LightTokens(
    bg = 0xFFF5F1EA, card = 0xFFFFFEFB, stroke = 0xFFEAE3D7, text = 0xFF2A2219, text2 = 0xFF6E6252, text3 = 0xFF7C6F5D,
    teal = 0xFF0B7A6B, tealLight = 0xFF0A8574, orange = 0xFFA84D00, red = 0xFFB82A22, blue = 0xFF235DB0,
    green = 0xFF277A3C, raised = 0xFFFFFFFF, sunken = 0xFFF0EBE2, track = 0xFFECE5D9,
    nav = 0xFFFCFAF6, navActive = 0xFFCDEADF, shadow = 0xFF4A3A24, shadowAlpha = 0.07f,
)

private val ALUMINIUM = LightTokens(
    bg = 0xFFE3E7EB, card = 0xFFFAFBFC, stroke = 0xFFD3D9E0, text = 0xFF10161E, text2 = 0xFF4C5664, text3 = 0xFF5F6977,
    teal = 0xFF077568, tealLight = 0xFF077F71, orange = 0xFFA64B00, red = 0xFFB82424, blue = 0xFF1B58B0,
    green = 0xFF1B763B, raised = 0xFFFFFFFF, sunken = 0xFFDFE3E8, track = 0xFFDBE1E7,
    nav = 0xFFEEF1F4, navActive = 0xFFBFE4DA, shadow = 0xFF0E1620, shadowAlpha = 0.09f,
)

// Paper: text3, tealLight and orange darkened a step to read on the white card (WCAG 4.5:1, LightSkinsTest)
private val PAPER = LightTokens(
    bg = 0xFFF3F0EA, card = 0xFFFFFEFC, stroke = 0xFFE5DED3, text = 0xFF28231F, text2 = 0xFF675D55, text3 = 0xFF7E726A,
    teal = 0xFF397C71, tealLight = 0xFF447F72, orange = 0xFFAC613A, red = 0xFFB84D48, blue = 0xFF5273B8,
    green = 0xFF34794B, raised = 0xFFFFFFFF, sunken = 0xFFECE7DE, track = 0xFFE9E3D9,
    nav = 0xFFFAF8F4, navActive = 0xFFD9E8DD, shadow = 0xFF493B31, shadowAlpha = 0.07f,
)

private fun c(v: Long) = Color(v)

/** «Внимание» on a light card: the amber of the author's light theme (LightBydColors.socYellow). */
private val WARNING_AMBER = Color(0xFFB45309)

/** The app palette of a light scheme: the author's tokens, the traffic lights dark enough for a light card. */
private fun skinPalette(t: LightTokens) = SkinPalette(
    navyDark = c(t.bg),
    navyDeep = c(t.sunken),
    navyMid = c(t.track),
    cardSurface = c(t.card),
    cardSurfaceElevated = c(t.raised),
    cardBorder = c(t.stroke),
    accentGreen = c(t.teal),
    accentBlue = c(t.blue),
    accentOrange = c(t.orange),
    accentTeal = c(t.tealLight),
    textPrimary = c(t.text),
    textSecondary = c(t.text2),
    textMuted = c(t.text3),
    chartGrid = c(t.stroke),
    navBarBackground = c(t.nav),
    navIndicator = c(t.navActive),
    socGreen = c(t.green),
    socYellow = WARNING_AMBER, // the olive read weakly on a light card (2026-12-11): the author's light amber
    socRed = c(t.red),
)

/**
 * The Graphite palette of a light scheme: flat white cards with a short soft shadow in the scheme's own shadow colour, dark text,
 * a dark Play key (its icon is drawn in the background colour), photos neither tinted blue nor darkened much.
 */
private fun grPalette(t: LightTokens) = GrDark.copy(
    bg = c(t.bg),
    bgGlow = c(t.bg),
    cardTop = c(t.card),
    cardBottom = c(t.card), // flat: a card fading into the grey background read as dirt (2026-12-12)
    cardEdge = c(t.stroke),
    cardEdgeTop = Color.White.copy(alpha = 0.7f),
    cardInnerGlow = Color.Transparent,
    cardOuterGlow = c(t.shadow).copy(alpha = t.shadowAlpha), // a short soft shadow (GraphiteCard), not the dark scheme's cloud
    divider = c(t.stroke),
    track = c(t.track),
    chip = c(t.raised),
    chipEdge = c(t.stroke),
    inset = c(t.sunken),
    insetEdge = c(t.shadow).copy(alpha = 0.12f),
    tabActive = c(t.raised),
    tabActiveEdge = c(t.stroke),
    textPrimary = c(t.text),
    textSecondary = c(t.text2),
    textTertiary = c(t.text3),
    electric = c(t.teal),
    fuel = c(t.orange),
    fuelDeep = lerp(c(t.orange), Color.Black, 0.15f),
    heat = c(t.red),
    cold = c(t.blue),
    coldDeep = lerp(c(t.blue), Color.Black, 0.25f),
    progressStart = c(t.blue),
    progressEnd = c(t.tealLight),
    playTop = c(t.text),
    playBottom = lerp(c(t.text), Color.Black, 0.25f),
    photoTint = Color(0xFFF4F6F8),
    photoShade = c(t.bg).copy(alpha = 0.35f),
    photoShadeBottom = c(t.bg).copy(alpha = 0.6f),
    look = PhotoLook(1f, 1f, 1f),
    edgeStyle = false,
    dimOpacity = 0.55f,
    accent = c(t.teal),
)

/** A light scheme's kit: Inter a weight step heavier, the author's corners, an outlined card, the iOS switch, the dot under the menu key. */
private val LIGHT_KIT = SkinKit(
    SkinFonts(SkinFont.INTER_HEAVIER, 0.97f), // one weight step heavier on white (2026-12-12)
    SkinCorners(CornerStyle.ROUNDED, 1f),
    SkinControls(SwitchStyle.IOS, CardStyle.OUTLINED, SliderStyle.MATERIAL, NavStyle.DOT),
    BackgroundStyle.AUTHOR,
)

private fun lightSkin(id: String, title: String, t: LightTokens, kit: SkinKit = LIGHT_KIT) = Skin(id, title, skinPalette(t), kit, gr = grPalette(t))

/** The light schemes: the choices for the light theme next to Classic (the author's light set). */
val LIGHT_SKINS: List<Skin> = listOf(
    lightSkin("porcelain", "Porcelain", PORCELAIN),
    lightSkin("ivory", "Ivory", IVORY),
    lightSkin("aluminium", "Aluminium", ALUMINIUM),
    lightSkin("paper", "Paper", PAPER, LIGHT_KIT.copy(fonts = SkinFonts(SkinFont.MANROPE, 0.98f))),
)

/**
 * The side rail's lit key (2026-12-12): on a fork light scheme ([lightScheme]) the pill is filled with [accent] and the
 * icon is white, so the menu carries colour; the author's light theme (Classic) and the dark schemes keep [indicator]
 * and [content]. Gives the pill's colour, then the icon's.
 */
fun railKeyColors(lightScheme: Boolean, selected: Boolean, indicator: Color, content: Color, accent: Color): Pair<Color, Color> =
    if (lightScheme && selected) accent to Color.White else indicator to content

/** [railKeyColors] for the scheme on screen. */
fun railKey(selected: Boolean, indicator: Color, content: Color): Pair<Color, Color> {
    val s = SkinState.current
    return railKeyColors(LIGHT_SKINS.any { it.id == s.id }, selected, indicator, content, s.palette.accentGreen)
}

/** A light scheme (its screen background is light): Material takes its light colour scheme, the dials dark ink. */
val SkinPalette.isLight: Boolean get() = navyDark.luminance() > LIGHT_LUMINANCE

private const val LIGHT_LUMINANCE = 0.5f
