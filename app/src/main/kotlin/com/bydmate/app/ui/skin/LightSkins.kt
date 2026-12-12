package com.bydmate.app.ui.skin

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.bydmate.app.ui.graphite.GrDark
import com.bydmate.app.ui.graphite.GrPalette
import com.bydmate.app.ui.graphite.PhotoLook
import com.bydmate.app.ui.theme.Skin
import com.bydmate.app.ui.theme.SkinPalette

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
    bg = 0xFFEEF1F4, card = 0xFFFFFFFF, stroke = 0xFFE1E6EC, text = 0xFF18212C, text2 = 0xFF5A6575, text3 = 0xFF8792A2,
    teal = 0xFF0E9A88, tealLight = 0xFF19BBA5, orange = 0xFFD06A10, red = 0xFFD93A3A, blue = 0xFF2C74D6,
    green = 0xFF2F9A55, raised = 0xFFFFFFFF, sunken = 0xFFEAEEF2, track = 0xFFE4E9EF,
    nav = 0xFFFAFBFC, navActive = 0xFFD9F1EC, shadow = 0xFF1E2A3A, shadowAlpha = 0.07f,
)

private val IVORY = LightTokens(
    bg = 0xFFF5F1EA, card = 0xFFFFFEFB, stroke = 0xFFEAE3D7, text = 0xFF2A2219, text2 = 0xFF6E6252, text3 = 0xFF9A8D7A,
    teal = 0xFF0F8F7E, tealLight = 0xFF1DB29B, orange = 0xFFC4600C, red = 0xFFC9362E, blue = 0xFF2F6FC4,
    green = 0xFF3A8F4C, raised = 0xFFFFFFFF, sunken = 0xFFF0EBE2, track = 0xFFECE5D9,
    nav = 0xFFFCFAF6, navActive = 0xFFDFF0E8, shadow = 0xFF4A3A24, shadowAlpha = 0.07f,
)

private val ALUMINIUM = LightTokens(
    bg = 0xFFE3E7EB, card = 0xFFFAFBFC, stroke = 0xFFD3D9E0, text = 0xFF10161E, text2 = 0xFF4C5664, text3 = 0xFF76808F,
    teal = 0xFF0B8C7C, tealLight = 0xFF14AB95, orange = 0xFFC25C08, red = 0xFFCC2F2F, blue = 0xFF2467C9,
    green = 0xFF278A49, raised = 0xFFFFFFFF, sunken = 0xFFDFE3E8, track = 0xFFDBE1E7,
    nav = 0xFFEEF1F4, navActive = 0xFFCFEAE3, shadow = 0xFF0E1620, shadowAlpha = 0.09f,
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

/** A light scheme's kit: Inter, the author's corners, an outlined card, the iOS switch, the dot under the menu key. */
private val LIGHT_KIT = SkinKit(
    SkinFonts(SkinFont.INTER, 0.97f),
    SkinCorners(CornerStyle.ROUNDED, 1f),
    SkinControls(SwitchStyle.IOS, CardStyle.OUTLINED, SliderStyle.MATERIAL, NavStyle.DOT),
    BackgroundStyle.AUTHOR,
)

private fun lightSkin(id: String, title: String, t: LightTokens) = Skin(id, title, skinPalette(t), LIGHT_KIT, gr = grPalette(t))

/** The light schemes: the choices for the light theme next to Classic (the author's light set). */
val LIGHT_SKINS: List<Skin> = listOf(
    lightSkin("porcelain", "Porcelain", PORCELAIN),
    lightSkin("ivory", "Ivory", IVORY),
    lightSkin("aluminium", "Aluminium", ALUMINIUM),
)

/** A light scheme (its screen background is light): Material takes its light colour scheme, the dials dark ink. */
val SkinPalette.isLight: Boolean get() = navyDark.luminance() > LIGHT_LUMINANCE

private const val LIGHT_LUMINANCE = 0.5f
