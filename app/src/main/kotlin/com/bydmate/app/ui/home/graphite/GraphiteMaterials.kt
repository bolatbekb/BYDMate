package com.bydmate.app.ui.home.graphite

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp

/*
 * The «Graphite» card materials: the texture tile, tone, glare and rim each look brings, plus the
 * material bitmaps. Split out of GraphiteCard so that file (the card structure) stays small; used
 * by CardLayers there, so the shared pieces are `internal`.
 */

/** Brushed metal's broad soft sheen across the upper third. */
internal val METAL_SHEEN = Brush.verticalGradient(
    0f to Color.Transparent, 0.16f to Color.White.copy(alpha = 0.04f), 0.34f to Color.Transparent,
)

/** Materials that carry brushed metal's sheen. */
internal val METAL_LIKE = setOf(GrMaterial.METAL, GrMaterial.TITANIUM)

/** The texture tile of [material], repeated; null for none, glass and piano black. */
internal fun materialBrush(material: GrMaterial): Brush? {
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
internal fun materialTone(material: GrMaterial, p: GrPalette, size: Size): Brush? = when (material) {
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
internal fun materialGlare(material: GrMaterial, size: Size): Brush? = when (material) {
    GrMaterial.GLASS -> glassGlare(size, 1f)
    GrMaterial.FROSTED_GLASS -> glassGlare(size, 0.65f)
    GrMaterial.PIANO_BLACK -> pianoGlare(size)
    else -> null
}

/** The light rim's strength at the top left; null for materials without one. */
internal fun materialRimAlpha(material: GrMaterial): Float? = when (material) {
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
internal fun glassRim(size: Size, alpha: Float): Brush = Brush.linearGradient(
    0f to Color.White.copy(alpha = alpha), 1f to Color.White.copy(alpha = 0f),
    start = Offset.Zero, end = Offset(size.width, size.height),
)

/**
 * The 2.5D bevel, lit from above like a phone's curved glass edge: a band along the edge that is
 * light on the top, neutral on the sides and dark on the bottom (drawn three times nested, so it
 * fades inwards), and a 1 px specular line on the top edge only.
 */
internal fun bevelBrushes(size: Size): Pair<Brush, Brush> {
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
