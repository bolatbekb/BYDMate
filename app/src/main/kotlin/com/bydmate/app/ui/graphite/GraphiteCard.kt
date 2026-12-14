package com.bydmate.app.ui.graphite

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.bydmate.app.ui.home.common.px

/* ---------------------------------------------------------------- card */

/** The card radius of the mockup (SPEC §5), in mockup px: 17 dp. The «Graphite» app skin scales its corners to it. */
internal const val GR_CARD_RADIUS = 34f

/*
 * The draw helpers below are @Composable and remember their drawWithCache modifier per key: a
 * fresh lambda on every call would make an unequal modifier, so each recomposition (the live
 * cards recompose about once a second) would drop the cache and rebuild paints, paths and brushes.
 */

/**
 * The card surface (SPEC §5): CardTop→CardBottom gradient, 1 px CardEdge contour and CardEdgeTop
 * top highlight drawn over the content (so they stay on top of a photo), clipped to [radius].
 * Graphite / Dark cast a `0 24 48 −12` CardOuterGlow shadow; Edge has a 28 px CardOuterGlow glow
 * outside and a 40 px CardInnerGlow inside. All shapes and paints are built once per size.
 *
 * The look from the settings ([LocalGrLook]) adds a material texture over the fill and under the
 * content (glass: a glare over it), the relief's light and shade, and the 2.5D bevel. A [photo]
 * card (the gallery) is covered by its picture: the relief lies over it and only glass shows.
 */
@Composable
fun Modifier.grCard(
    p: GrPalette,
    radius: Float = GR_CARD_RADIUS,
    photo: Boolean = false,
    look: GrLook = LocalGrLook.current,
): Modifier = this then remember(p, radius, look, photo) { cardModifier(p, radius, look, photo) }

private fun cardModifier(p: GrPalette, radius: Float, look: GrLook, photo: Boolean): Modifier =
    cardShadow(p, radius).clip(RoundedCornerShape(px(radius))).then(cardSurface(p, radius, look, photo))

/**
 * «Оформление» as a layer over any colour scheme's card (owner 2026-12-09): the card's own [fill] with [look]'s material,
 * relief and 2.5D edges, clipped to [shape]; under the content the fill, tone, texture, sheen and relief, over it the
 * glass glare and rim, the relief's rim and the bevel. None of the Graphite card's shadow, contour or glow: the scheme's
 * card keeps its own border, brackets and stripe. A plain look adds nothing. [p] gives the light colours (cardEdgeTop).
 */
@Composable
fun Modifier.surfaceLook(look: GrLook, fill: Color, p: GrPalette, shape: Shape): Modifier {
    if (look.plain) return this
    return this then remember(look, fill, p, shape) { surfaceModifier(look, fill, p, shape) }
}

private fun surfaceModifier(look: GrLook, fill: Color, p: GrPalette, shape: Shape): Modifier = Modifier.drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val clip = Path().apply { addOutline(outline) }
    val r = (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
    val layers = CardLayers(p.copy(cardTop = fill, cardBottom = fill), look, false, size, r, px(1).toPx(), surface = true)
    onDrawWithContent {
        clipPath(clip) { layers.drawUnder(this) }
        drawContent()
        clipPath(clip) { layers.drawOver(this) }
    }
}

/**
 * Edge's CardOuterGlow glow around the card; elsewhere its `0 24 48 −12` shadow. A light scheme casts a short soft
 * `0 6 24 −4` one: the long dark shadow lay as a grey cloud under the cards on a light background (2026-12-12).
 */
private fun cardShadow(p: GrPalette, radius: Float): Modifier = Modifier.drawWithCache {
    val u = px(1).toPx()
    val r = px(radius).toPx()
    val box = Rect(Offset.Zero, size)
    if (p.edgeStyle) {
        val glow = blurPaint(p.cardOuterGlow, 28 * u)
        onDrawBehind { drawNativeRoundRect(box, r, glow) }
    } else {
        val light = p.isLight
        val spread = (if (light) 4 else 12) * u
        val shadow = blurPaint(p.cardOuterGlow, (if (light) 24 else 48) * u)
        val rect = box.deflate(spread).translate(0f, (if (light) 6 else 24) * u)
        val rr = (r - spread).coerceAtLeast(0f)
        onDrawBehind { drawNativeRoundRect(rect, rr, shadow) }
    }
}

/** The card's fill, texture and relief under the content; glare, inner glow, contour and rims over it. */
private fun cardSurface(p: GrPalette, radius: Float, look: GrLook, photo: Boolean): Modifier = Modifier.drawWithCache {
    val layers = CardLayers(p, look, photo, size, px(radius).toPx(), px(1).toPx())
    onDrawWithContent {
        layers.drawUnder(this)
        drawContent()
        layers.drawOver(this)
    }
}

/**
 * What [cardSurface] draws for one [size], built once: [r] the radius and [u] one mockup px, in canvas px. As a
 * [surface] (surfaceLook, over another scheme's card) it has no contour or inner glow, and the top rim only with relief.
 */
@Suppress("LongParameterList") // the palette, the look, and the card's geometry
private class CardLayers(
    private val p: GrPalette,
    look: GrLook,
    private val photo: Boolean,
    size: Size,
    private val r: Float,
    private val u: Float,
    private val surface: Boolean = false,
) {
    private val fill = Brush.verticalGradient(reliefFill(p, look.relief))
    private val tone = if (photo) null else materialTone(look.material, p, size)
    private val texture = if (photo) null else materialBrush(look.material)
    private val sheen = if (!photo && look.material in METAL_LIKE) METAL_SHEEN else null
    private val relief = reliefShade(look.relief, p.isLight)
    private val glare = materialGlare(look.material, size)
    private val rim = materialRimAlpha(look.material)?.let { glassRim(size, it) }
    private val topRim = when {
        look.relief == GrRelief.CONCAVE -> null
        surface && look.relief == GrRelief.FLAT -> null
        else -> topHighlightPath(size, r, u)
    }
    private val bottomRim = if (look.relief == GrRelief.CONCAVE) bottomHighlightPath(size, r, u) else null
    private val bevel = if (look.edges25d) bevelBrushes(size) else null
    private val inner = if (!surface && p.edgeStyle && p.cardInnerGlow.alpha > 0f) {
        insetShadowPath(size, r, 0f, 80 * u) to blurPaint(p.cardInnerGlow, 40 * u)
    } else null

    /** Under the content: fill, material tone, texture, sheen, and the relief unless a photo covers the card. */
    fun drawUnder(scope: DrawScope) = with(scope) {
        drawRect(fill)
        tone?.let { drawRect(it) }
        texture?.let { drawRect(it) }
        sheen?.let { drawRect(it) }
        if (!photo) relief?.let { drawRect(it) }
    }

    /** Over the content: a photo's relief, the glass glare, the inner glow, the contour and the rims. */
    fun drawOver(scope: DrawScope) = with(scope) {
        if (photo) relief?.let { drawRect(it) }
        glare?.let { drawRect(it) }
        inner?.let { (path, paint) -> drawNativePath(path, paint) }
        if (!surface) {
            drawRoundRect(
                p.cardEdge, topLeft = Offset(u / 2, u / 2), size = Size(size.width - u, size.height - u),
                cornerRadius = CornerRadius(r - u / 2), style = Stroke(u),
            )
        }
        topRim?.let { drawPath(it, p.cardEdgeTop) }
        bottomRim?.let { drawPath(it, p.cardEdgeTop.copy(alpha = p.cardEdgeTop.alpha * 0.6f)) }
        rim?.let { drawRim(it, 1.5f * u, r) }
        bevel?.let { (band, line) ->
            // Three nested rims of the same faint band: strongest at the very edge, fading
            // inwards over ~10 px, the way a curved glass edge catches the light.
            drawRim(band, 3 * u, r)
            drawRim(band, 6 * u, r)
            drawRim(band, 10 * u, r)
            drawRim(line, u, r)
        }
    }

    /** A rounded stroke of [width] whose outer edge lies on the card's edge. */
    private fun DrawScope.drawRim(brush: Brush, width: Float, radius: Float) {
        val h = width / 2
        drawRoundRect(
            brush, topLeft = Offset(h, h), size = Size(size.width - width, size.height - width),
            cornerRadius = CornerRadius((radius - h).coerceAtLeast(0f)), style = Stroke(width),
        )
    }
}

/**
 * The card fill: convex lifts the top a little and sinks the bottom. On a light scheme the light does the work: a
 * brighter top and a bottom sunk only a touch, so the card does not go grey at the bottom (2026-12-11).
 */
private fun reliefFill(p: GrPalette, relief: GrRelief): List<Color> = when (relief) {
    GrRelief.CONVEX -> if (p.isLight) {
        listOf(lerp(p.cardTop, Color.White, LIGHT_LIFT), lerp(p.cardBottom, Color.Black, LIGHT_SINK))
    } else {
        listOf(lerp(p.cardTop, Color.White, 0.035f), lerp(p.cardBottom, Color.Black, 0.18f))
    }
    else -> listOf(p.cardTop, p.cardBottom)
}

/** Light and shade of the relief across the card height; null when flat. Softer shade on a [light] scheme. */
private fun reliefShade(relief: GrRelief, light: Boolean): Brush? = when (relief) {
    GrRelief.FLAT -> null
    GrRelief.CONVEX -> Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (light) LIGHT_GLARE else 0.045f), 0.45f to Color.Transparent,
        0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = if (light) LIGHT_SHADE else 0.18f),
    )
    GrRelief.CONCAVE -> Brush.verticalGradient(
        0f to Color.Black.copy(alpha = if (light) LIGHT_SHADE else 0.22f), 0.25f to Color.Transparent,
        0.7f to Color.Transparent, 1f to Color.White.copy(alpha = if (light) LIGHT_GLARE else 0.03f),
    )
}

private const val LIGHT_LIFT = 0.5f
private const val LIGHT_SINK = 0.04f
private const val LIGHT_GLARE = 0.5f
private const val LIGHT_SHADE = 0.06f
