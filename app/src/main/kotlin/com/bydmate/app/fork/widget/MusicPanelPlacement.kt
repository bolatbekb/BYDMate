package com.bydmate.app.fork.widget

/** Where the player panel slides out of the widget card. */
enum class MusicPanelSide { RIGHT, LEFT, BELOW, ABOVE }

/** The panel's window: its top-left corner and the side it sits on. */
data class MusicPanelSpot(val x: Int, val y: Int, val side: MusicPanelSide)

/**
 * fork: the player panel beside the floating widget (owner 2026-12-21 mockup): the card's own size, [gap] away from it
 * (the widget buttons' pocket gap), on the side with the room — a card in the left half opens to the right, in the
 * right half to the left; with no room beside it, below or above. Pure, so the choice is unit-tested. All values are
 * screen pixels.
 */
object MusicPanelPlacement {
    @Suppress("LongParameterList") // the card's box, the gap and the screen: one decision
    fun spot(x: Int, y: Int, w: Int, h: Int, screenW: Int, screenH: Int, gap: Int = 0): MusicPanelSpot {
        val right = x + w + gap + w <= screenW
        val left = x - gap - w >= 0
        val leftHalf = x + w / 2 < screenW / 2
        val side = when {
            leftHalf && right -> MusicPanelSide.RIGHT
            !leftHalf && left -> MusicPanelSide.LEFT
            right -> MusicPanelSide.RIGHT
            left -> MusicPanelSide.LEFT
            y + h + gap + h <= screenH -> MusicPanelSide.BELOW
            else -> MusicPanelSide.ABOVE
        }
        return when (side) {
            MusicPanelSide.RIGHT -> MusicPanelSpot(x + w + gap, y, side)
            MusicPanelSide.LEFT -> MusicPanelSpot(x - gap - w, y, side)
            MusicPanelSide.BELOW -> MusicPanelSpot(x, y + h + gap, side)
            MusicPanelSide.ABOVE -> MusicPanelSpot(x, (y - gap - h).coerceAtLeast(0), side)
        }
    }
}

/**
 * fork: the panel shows only while music plays (owner 2026-12-26): a paused or stopped player hides it after
 * [PAUSE_GRACE_MS], so a pause tapped on the panel can still be undone on it.
 */
object MusicPanelVisibility {
    const val PAUSE_GRACE_MS = 5_000L

    /** [lastPlayingMs]: when the player was last seen playing (elapsedRealtime), 0 = not since the widget came. */
    fun shows(hasTrack: Boolean, isPlaying: Boolean, nowMs: Long, lastPlayingMs: Long): Boolean = when {
        !hasTrack -> false
        isPlaying -> true
        lastPlayingMs <= 0L -> false
        else -> nowMs - lastPlayingMs < PAUSE_GRACE_MS
    }
}
