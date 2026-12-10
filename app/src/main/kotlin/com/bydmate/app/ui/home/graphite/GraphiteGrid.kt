package com.bydmate.app.ui.home.graphite

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import com.bydmate.app.ui.home.common.px

/**
 * The grid of the Graphite blocks (tools/graphite/design, SPEC §2), now drawn by the «Graphite» brick of «Моя панель»
 * (the Graphite home itself was retired for it, owner 2026-12-10), and the background of the Graphite look.
 */

/** Width of both side columns (mockup px); the centre keeps what 790 + 820 left it. */
internal const val SIDE_COLUMN = 805f

/** Temps and Trip share one height: 366 with the PM2.5 line, 290 without. */
internal fun bottomCardHeight(hasPmRow: Boolean): Float = if (hasPmRow) 366f else 290f

/**
 * Bg, plus the BgGlow radial where the variant has one: CSS `radial-gradient(1600px 900px at
 * 50% 40%, BgGlow, Bg 70%)`, i.e. an ellipse with radii 1600 × 900 reaching Bg at 70 %.
 * The screen background of the «Graphite» app skin (ui/skin/GraphiteSkinParts.kt).
 */
@Composable
internal fun Modifier.grBackground(p: GrPalette): Modifier = this then remember(p) { backgroundModifier(p) }

private fun backgroundModifier(p: GrPalette): Modifier = Modifier.drawWithCache {
    val u = px(1).toPx()
    val c = Offset(size.width * 0.5f, size.height * 0.4f)
    val rx = 1600 * u
    val glow = if (p.bgGlow == p.bg) null else Brush.radialGradient(0f to p.bgGlow, 0.7f to p.bg, 1f to p.bg, center = c, radius = rx)
    onDrawBehind {
        drawRect(p.bg)
        // the ellipse is wider than the frame: clip so it never paints the letterbox
        if (glow != null) clipRect { scale(1f, 900f / 1600f, pivot = c) { drawCircle(glow, radius = rx, center = c) } }
    }
}
