package com.bydmate.app.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bydmate.app.ui.theme.SkinState

// fork-local. The author's side rail (5.0.0) drew a full-height flat strip with a hairline on its right; the rest of
// the app sits on rounded cards, so the rail is a card too (owner, 2026-12-11): set in from the screen's top, bottom and
// left edges, in the scheme's card corners, with the card edge. AppNavigation calls it from one marked line.

/** The rail's surface: [fill] in the scheme's card shape with an [edge] rim, inset from the screen edges. */
@Composable
fun Modifier.skinRailCard(fill: Color, edge: Color): Modifier {
    val shape = shapeFor(SkinState.current.kit.corners, RAIL_CORNER)
    return this
        .padding(start = RAIL_INSET, top = RAIL_INSET, bottom = RAIL_INSET)
        .clip(shape)
        .background(fill)
        .border(1.dp, edge, shape)
}

private val RAIL_INSET = 12.dp
private val RAIL_CORNER = 16.dp
