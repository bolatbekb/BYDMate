package com.bydmate.app.ui.skin

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bydmate.app.ui.theme.SkinState

// fork-local. The author's side rail (5.0.0) drew a full-height flat strip with a hairline on its right; the rest of
// the app sits on rounded cards, so the rail is a card too (owner, 2026-12-11): set in from the screen's top, bottom and
// left edges, in the scheme's card corners. Since 2026-12-14 (owner) it is drawn as the tiles' card: the scheme's card
// style (stripe, brackets, border, the Graphite card) and «Оформление» (material, relief, 2.5D edges) — skinCardSurface.
// AppNavigation calls it from one marked line.

/** The rail's surface: [fill] as the scheme's card, [edge] rim where the style draws no border, inset from the screen edges. */
@Composable
fun Modifier.skinRailCard(fill: Color, edge: Color): Modifier {
    val shape = shapeFor(SkinState.current.kit.corners, RAIL_CORNER)
    return this
        .padding(start = RAIL_INSET, top = RAIL_INSET, bottom = RAIL_INSET)
        .skinCardSurface(fill, edge, shape)
}

/**
 * The rail's container under the card style [look]: [fill] at the style's alpha (a see-through or border-only style
 * leaves the rail alike); empty when «Оформление» is [layered] over it, the layer then draws the fill itself.
 */
internal fun railContainer(look: CardLook, fill: Color, layered: Boolean): Color = when {
    layered -> Color.Transparent
    look.containerAlpha == 1f -> fill
    else -> fill.copy(alpha = fill.alpha * look.containerAlpha)
}

private val RAIL_INSET = 12.dp
private val RAIL_CORNER = 16.dp
