package com.bydmate.app.ui.home.graphite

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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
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
fun Modifier.grCard(p: GrPalette, radius: Float = GR_CARD_RADIUS, photo: Boolean = false): Modifier {
    val look = LocalGrLook.current
    return this then remember(p, radius, look, photo) { cardModifier(p, radius, look, photo) }
}

private fun cardModifier(p: GrPalette, radius: Float, look: GrLook, photo: Boolean): Modifier =
    cardShadow(p, radius).clip(RoundedCornerShape(px(radius))).then(cardSurface(p, radius, look, photo))

/** Edge's CardOuterGlow glow around the card; elsewhere its `0 24 48 −12` shadow. */
private fun cardShadow(p: GrPalette, radius: Float): Modifier = Modifier.drawWithCache {
    val u = px(1).toPx()
    val r = px(radius).toPx()
    val box = Rect(Offset.Zero, size)
    if (p.edgeStyle) {
        val glow = blurPaint(p.cardOuterGlow, 28 * u)
        onDrawBehind { drawNativeRoundRect(box, r, glow) }
    } else {
        val spread = 12 * u
        val shadow = blurPaint(p.cardOuterGlow, 48 * u)
        val rect = box.deflate(spread).translate(0f, 24 * u)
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

/** What [cardSurface] draws for one [size], built once: [r] the radius and [u] one mockup px, in canvas px. */
private class CardLayers(
    private val p: GrPalette,
    look: GrLook,
    private val photo: Boolean,
    size: Size,
    private val r: Float,
    private val u: Float,
) {
    private val fill = Brush.verticalGradient(reliefFill(p, look.relief))
    private val tone = if (photo) null else materialTone(look.material, p, size)
    private val texture = if (photo) null else materialBrush(look.material)
    private val sheen = if (!photo && look.material in METAL_LIKE) METAL_SHEEN else null
    private val relief = reliefShade(look.relief)
    private val glare = materialGlare(look.material, size)
    private val rim = materialRimAlpha(look.material)?.let { glassRim(size, it) }
    private val topRim = if (look.relief == GrRelief.CONCAVE) null else topHighlightPath(size, r, u)
    private val bottomRim = if (look.relief == GrRelief.CONCAVE) bottomHighlightPath(size, r, u) else null
    private val bevel = if (look.edges25d) bevelBrushes(size) else null
    private val inner = if (p.edgeStyle && p.cardInnerGlow.alpha > 0f) {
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
        drawRoundRect(
            p.cardEdge, topLeft = Offset(u / 2, u / 2), size = Size(size.width - u, size.height - u),
            cornerRadius = CornerRadius(r - u / 2), style = Stroke(u),
        )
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

/** The card fill: convex lifts the top a little and sinks the bottom. */
private fun reliefFill(p: GrPalette, relief: GrRelief): List<Color> = when (relief) {
    GrRelief.CONVEX -> listOf(lerp(p.cardTop, Color.White, 0.035f), lerp(p.cardBottom, Color.Black, 0.18f))
    else -> listOf(p.cardTop, p.cardBottom)
}

/** Light and shade of the relief across the card height; null when flat. */
private fun reliefShade(relief: GrRelief): Brush? = when (relief) {
    GrRelief.FLAT -> null
    GrRelief.CONVEX -> Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.045f), 0.45f to Color.Transparent,
        0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.18f),
    )
    GrRelief.CONCAVE -> Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.22f), 0.25f to Color.Transparent,
        0.7f to Color.Transparent, 1f to Color.White.copy(alpha = 0.03f),
    )
}

/** Brushed metal's broad soft sheen across the upper third. */
private val METAL_SHEEN = Brush.verticalGradient(
    0f to Color.Transparent, 0.16f to Color.White.copy(alpha = 0.04f), 0.34f to Color.Transparent,
)

/** Materials that carry brushed metal's sheen. */
private val METAL_LIKE = setOf(GrMaterial.METAL, GrMaterial.TITANIUM)

/** The texture tile of [material], repeated; null for none, glass and piano black. */
private fun materialBrush(material: GrMaterial): Brush? {
    val image = when (material) {
        GrMaterial.NONE, GrMaterial.GLASS, GrMaterial.PIANO_BLACK -> return null
        GrMaterial.METAL, GrMaterial.TITANIUM -> TextureImages.metal
        GrMaterial.SAND_FINE -> TextureImages.sandFine
        GrMaterial.CONCRETE -> TextureImages.concrete
        GrMaterial.FROSTED_GLASS -> TextureImages.frosted
        GrMaterial.HONEYCOMB -> TextureImages.honeycomb
        GrMaterial.DARK_WOOD -> TextureImages.wood
    }
    return ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
}

/**
 * The colour laid over the fill under the texture: piano black deepens it, dark wood warms it,
 * titanium takes a faint anodised tint of the scheme's accent, frosted glass a milky haze.
 */
private fun materialTone(material: GrMaterial, p: GrPalette, size: Size): Brush? = when (material) {
    GrMaterial.PIANO_BLACK -> SolidColor(Color.Black.copy(alpha = 0.45f))
    GrMaterial.DARK_WOOD -> Brush.verticalGradient(
        0f to WOOD_TONE.copy(alpha = 0.24f), 1f to lerp(WOOD_TONE, Color.Black, 0.5f).copy(alpha = 0.26f),
    )
    GrMaterial.TITANIUM -> Brush.linearGradient(
        0f to p.electric.copy(alpha = 0.05f), 0.5f to TITANIUM_BLUE.copy(alpha = 0.06f),
        1f to p.electric.copy(alpha = 0.05f),
        start = Offset.Zero, end = Offset(size.width, 0f),
    )
    GrMaterial.FROSTED_GLASS -> SolidColor(Color.White.copy(alpha = 0.025f))
    else -> null
}

private val WOOD_TONE = Color(0xFF784826)
private val TITANIUM_BLUE = Color(0xFF8CAAFF)

/** The glare over the content: glass, softer on frosted glass, a sharp reflection on piano black. */
private fun materialGlare(material: GrMaterial, size: Size): Brush? = when (material) {
    GrMaterial.GLASS -> glassGlare(size, 1f)
    GrMaterial.FROSTED_GLASS -> glassGlare(size, 0.65f)
    GrMaterial.PIANO_BLACK -> pianoGlare(size)
    else -> null
}

/** The light rim's strength at the top left; null for materials without one. */
private fun materialRimAlpha(material: GrMaterial): Float? = when (material) {
    GrMaterial.GLASS -> 0.3f
    GrMaterial.FROSTED_GLASS -> 0.22f
    GrMaterial.PIANO_BLACK -> 0.4f
    else -> null
}

/** Glass: a soft diagonal glare band at 16–27 % of the diagonal and a faint one near 52 %, scaled by [k]. */
private fun glassGlare(size: Size, k: Float): Brush {
    val clear = Color.White.copy(alpha = 0f)
    return Brush.linearGradient(
        0f to clear, 0.155f to clear,
        0.16f to Color.White.copy(alpha = 0.075f * k), 0.27f to Color.White.copy(alpha = 0.03f * k),
        0.285f to clear, 0.5f to clear,
        0.51f to Color.White.copy(alpha = 0.03f * k), 0.54f to Color.White.copy(alpha = 0.012f * k),
        0.55f to clear, 1f to clear,
        start = Offset.Zero, end = Offset(size.width, size.height),
    )
}

/** Piano black: a sharp-edged reflection band at 31–42 % of the diagonal and a thin one near 62 %. */
private fun pianoGlare(size: Size): Brush {
    val clear = Color.White.copy(alpha = 0f)
    return Brush.linearGradient(
        0f to clear, 0.3f to clear,
        0.31f to Color.White.copy(alpha = 0.13f), 0.42f to Color.White.copy(alpha = 0.04f),
        0.43f to clear, 0.6f to clear,
        0.61f to Color.White.copy(alpha = 0.05f), 0.64f to clear, 1f to clear,
        start = Offset.Zero, end = Offset(size.width, size.height),
    )
}

/** The light rim: white at [alpha] at the top left fading out towards the bottom right. */
private fun glassRim(size: Size, alpha: Float): Brush = Brush.linearGradient(
    0f to Color.White.copy(alpha = alpha), 1f to Color.White.copy(alpha = 0f),
    start = Offset.Zero, end = Offset(size.width, size.height),
)

/**
 * The 2.5D bevel, lit from above like a phone's curved glass edge: a band along the edge that is
 * light on the top, neutral on the sides and dark on the bottom (drawn three times nested, so it
 * fades inwards), and a 1 px specular line on the top edge only.
 */
private fun bevelBrushes(size: Size): Pair<Brush, Brush> {
    val band = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.05f), 0.10f to Color.Transparent,
        0.88f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.09f),
        startY = 0f, endY = size.height,
    )
    val line = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.26f), 0.06f to Color.Transparent,
        startY = 0f, endY = size.height,
    )
    return band to line
}

/** The material tiles as bitmaps, each built on first use and kept. */
private object TextureImages {
    val sandFine by lazy { GrTextures.sandFine().toImage() }
    val metal by lazy { GrTextures.metal().toImage() }
    val concrete by lazy { GrTextures.concrete().toImage() }
    val frosted by lazy { GrTextures.frosted().toImage() }
    val honeycomb by lazy { GrTextures.honeycomb().toImage() }
    val wood by lazy { GrTextures.wood().toImage() }

    private fun GrTile.toImage(): ImageBitmap =
        android.graphics.Bitmap.createBitmap(argb, width, height, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}
