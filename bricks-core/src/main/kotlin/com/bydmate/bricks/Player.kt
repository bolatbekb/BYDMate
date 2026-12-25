package com.bydmate.bricks

/** How the player lays out at a size. */
enum class PlayerLayout { MINI, COMPACT, FULL }

/** A short row (up to 3 cells) is the mini player, a 2-row box the compact one; a long row and a taller box the full one. */
fun playerLayout(size: BrickSize): PlayerLayout = when {
    size.form == SizeForm.CELL || (size.form == SizeForm.ROW && size.w <= 3) -> PlayerLayout.MINI
    size.form == SizeForm.BOX && size.h <= 2 -> PlayerLayout.COMPACT
    else -> PlayerLayout.FULL
}

/** The FULL (Graphite-style) sizes' parts; [stacked] puts the art above the text. */
data class PlayerParts(
    val artist: Boolean,
    val progress: Boolean,
    val source: Boolean,
    val stacked: Boolean = false,
)

/**
 * From 3 rows: 3 wide stacks the art above the text, and only 3×3 drops the progress and the source line (owner: 4×3
 * keeps the progress). Anything lower: the artist and the source, no progress.
 */
fun playerParts(size: BrickSize): PlayerParts {
    if (size.form != SizeForm.BOX || size.h < 3) return PlayerParts(artist = true, progress = false, source = true)
    val narrow = size.w <= 3
    val small = narrow && size.h == 3
    return PlayerParts(artist = true, progress = !small, source = !small, stacked = narrow)
}
