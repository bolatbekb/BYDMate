package com.bydmate.app.ui.graphite

import androidx.compose.foundation.layout.Arrangement

// fork-local. The info strips at the foot of the range and climate blocks (SOH · 12 V · insulation; PM2.5): taller, in
// larger type, their items spread from the block's left edge to its right one (owner 2026-12-12).

/** The strip's type and its smallest fitted size, mockup px (the rest of a block's small type is 19). */
internal const val STRIP_FONT = 24f
internal const val STRIP_MIN_FONT = 18f

/** The strip's icons, mockup px. */
internal const val STRIP_ICON = 28f

/** What the strip adds to its vertical padding, mockup px. */
internal const val STRIP_PAD_EXTRA = 6

/** Item [i] of [n] in a strip: the first at the left edge, the last at the right one, the rest centred. */
internal fun stripArrangement(i: Int, n: Int): Arrangement.Horizontal = when {
    i == 0 -> Arrangement.Start
    i == n - 1 -> Arrangement.End
    else -> Arrangement.Center
}
