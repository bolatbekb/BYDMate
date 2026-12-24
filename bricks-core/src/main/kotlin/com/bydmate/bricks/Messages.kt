package com.bydmate.bricks

/** The look of the «Центр сообщений» tile: healthy, the worst active severity, or no data. */
enum class MessagesTone { OK, INFO, WARNING, CRITICAL, NO_DATA }

/**
 * The tile's tone. [severities] are the active alerts' severity ordinals (0 INFO, 1 WARNING, 2 CRITICAL), so
 * the core knows nothing of the app's alert types. Still loading counts as no data, never as healthy.
 */
fun messagesTone(loading: Boolean, noData: Boolean, severities: List<Int>): MessagesTone = when {
    loading || noData -> MessagesTone.NO_DATA
    severities.isEmpty() -> MessagesTone.OK
    else -> when (severities.max()) {
        0 -> MessagesTone.INFO
        1 -> MessagesTone.WARNING
        else -> MessagesTone.CRITICAL
    }
}

/** How many alert rows a size shows at once: none at 1×1 (the circle), one in a row, then as many as fit. */
fun messagesLines(size: BrickSize): Int = when (size) {
    BrickSize.C1x1, BrickSize.C1x2 -> 0
    BrickSize.C2x1, BrickSize.C3x1, BrickSize.C5x1 -> 1
    BrickSize.S, BrickSize.C4x2 -> 2
    BrickSize.C3x3, BrickSize.M -> 3
    BrickSize.C3x4, BrickSize.C4x4, BrickSize.L, BrickSize.C12x6, BrickSize.C6x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C7x6, BrickSize.C8x6 -> 4
}

/**
 * Where the window of [lines] rows over [keys] stands now: at [lastShownKey] (the top row shown) while it
 * is in the list; once it is gone, at [lastStart] clamped into the list, so the row that slid into its
 * place shows and no frame is empty. 0 when everything fits.
 */
fun windowStart(keys: List<String>, lastShownKey: String?, lastStart: Int, lines: Int): Int {
    if (lines <= 0 || keys.size <= lines) return 0
    val at = keys.indexOf(lastShownKey)
    return if (at >= 0) at else lastStart.coerceIn(0, keys.size - 1)
}

/**
 * The next window's start: [lines] past the shown top key, back to 0 past the end. When the shown key has
 * cleared, the window stays at its old place ([windowStart]): the rows there are new to the driver.
 */
fun nextWindowStart(keys: List<String>, lastShownKey: String?, lastStart: Int, lines: Int): Int {
    if (lines <= 0 || keys.size <= lines) return 0
    val at = keys.indexOf(lastShownKey)
    if (at < 0) return windowStart(keys, lastShownKey, lastStart, lines)
    val next = at + lines
    return if (next >= keys.size) 0 else next
}
