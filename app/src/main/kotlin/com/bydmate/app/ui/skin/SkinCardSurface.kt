package com.bydmate.app.ui.skin

import androidx.compose.material3.CardColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.bydmate.app.ui.home.graphite.GrLook
import com.bydmate.app.ui.home.graphite.surfaceLook
import com.bydmate.app.ui.theme.SkinState

// fork: «Оформление» (AppLook: material, relief, 2.5D edges) over any colour scheme's card (owner 2026-12-09); the
// skinned Card (SkinCard.kt) asks these two.

/** «Оформление» over a non-Graphite card: the window's outermost card and a look that is not plain; null otherwise. */
internal fun surfaceFor(look: CardLook, depth: Int): GrLook? =
    if (look.graphite || depth > 0) null else AppLook.look.takeIf { !it.plain }

/**
 * The [surface] layer in the card's own colour (its container at the style's alpha; a disabled card's disabled colour),
 * `Modifier` when none.
 */
@Composable
internal fun surfaceLayer(surface: GrLook?, colors: CardColors, look: CardLook, shape: Shape, enabled: Boolean = true): Modifier {
    if (surface == null) return Modifier
    val fill = (if (enabled) colors.containerColor else colors.disabledContainerColor).let { it.copy(alpha = it.alpha * look.containerAlpha) }
    return Modifier.surfaceLook(surface, fill, SkinState.grPalette, shape)
}
