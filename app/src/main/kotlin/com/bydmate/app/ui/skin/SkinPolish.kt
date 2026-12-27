package com.bydmate.app.ui.skin

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bydmate.app.ui.theme.BydColors
import com.bydmate.app.ui.theme.BydPolishColors
import com.bydmate.app.ui.theme.SkinState

// fork: the author's 5.2.1 look (calm glass, wells, capsules — BydPolish.kt) is his Classic look. In the fork's own
// colour schemes (owner 2026-12-27) those surfaces draw as the scheme's cards in the scheme's colours instead.

/** The author's look is on: Classic, dark or light. Every other scheme draws the fork's look. */
fun authorPolishOn(): Boolean = SkinState.current.id == "classic"

/**
 * The polish tokens out of the scheme's own colours: flat (no gradient, highlight, inner shadow or lens), the card
 * and its border, the scheme's track and nav indicator. Null in Classic, where the author's tokens stay.
 */
fun skinPolishColors(c: BydColors): BydPolishColors? {
    if (authorPolishOn()) return null
    val none = Color.Transparent
    return BydPolishColors(
        glassTop = c.cardSurface, glassBottom = c.cardSurface, glassBorder = c.cardBorder, glassHighlight = none,
        rowGlassTop = c.cardSurfaceElevated, rowGlassBottom = c.cardSurfaceElevated, rowGlassBorder = c.divider,
        rowGlassHighlight = none,
        wellBackground = c.navyDeep, wellTrack = c.barTrack, wellInnerShadow = none, wellInnerHighlight = none,
        pillTray = c.cardSurface, pillActiveTop = c.navIndicator, pillActiveBottom = c.navIndicator, pillActiveBorder = none,
        gaugeLensCenter = none, gaugeLensMid = none, gaugeLensEdge = none, gaugeTrack = c.barTrack, gaugeArcHighlight = none,
        chartBarTop = c.accentGreen, chartBarBottom = c.accentGreen,
        carSpecular = none, carGroundShadow = none,
    )
}

/**
 * [com.bydmate.app.ui.components.bydGlassSurface] in a fork scheme: the scheme's card (its «Оформление», border and
 * corners) under the content, and the author's status bar on the start edge kept, since it carries meaning.
 */
@Composable
fun Modifier.skinGlassSurface(
    cornerRadius: Dp,
    subtle: Boolean,
    accentBarColor: Color?,
    borderOverride: Color?,
    colors: BydColors,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val fill = if (subtle) colors.cardSurfaceElevated else colors.cardSurface
    val surface = this.skinCardSurface(fill, borderOverride ?: colors.cardBorder, shape)
    if (accentBarColor == null) return surface
    return surface.drawWithContent {
        drawContent()
        val w = ACCENT_BAR.toPx()
        val inset = ACCENT_INSET.toPx().coerceAtMost(size.height * 0.25f)
        val h = (size.height - inset * 2f).coerceAtLeast(0f)
        if (h > 0f) drawRoundRect(accentBarColor, Offset(0f, inset), Size(w, h), CornerRadius(w, w))
    }
}

private val ACCENT_BAR = 3.dp
private val ACCENT_INSET = 7.dp
