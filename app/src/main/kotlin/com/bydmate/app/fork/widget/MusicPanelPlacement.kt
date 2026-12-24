package com.bydmate.app.fork.widget

/** Where the player panel slides out of the widget card. */
enum class MusicPanelSide { RIGHT, LEFT, BELOW, ABOVE }

/** The panel's window: its top-left corner and the side it sits on. */
data class MusicPanelSpot(val x: Int, val y: Int, val side: MusicPanelSide)

/**
 * fork: the player panel beside the floating widget (owner 2026-12-21 mockup): the card's own size, on the side with
 * the room — a card in the left half opens to the right, in the right half to the left; with no room beside it, below
 * or above. Pure, so the choice is unit-tested. All values are screen pixels.
 */
object MusicPanelPlacement {
    @Suppress("LongParameterList") // the card's box and the screen: one decision
    fun spot(x: Int, y: Int, w: Int, h: Int, screenW: Int, screenH: Int): MusicPanelSpot {
        val right = x + w + w <= screenW
        val left = x - w >= 0
        val leftHalf = x + w / 2 < screenW / 2
        val side = when {
            leftHalf && right -> MusicPanelSide.RIGHT
            !leftHalf && left -> MusicPanelSide.LEFT
            right -> MusicPanelSide.RIGHT
            left -> MusicPanelSide.LEFT
            y + h + h <= screenH -> MusicPanelSide.BELOW
            else -> MusicPanelSide.ABOVE
        }
        return when (side) {
            MusicPanelSide.RIGHT -> MusicPanelSpot(x + w, y, side)
            MusicPanelSide.LEFT -> MusicPanelSpot(x - w, y, side)
            MusicPanelSide.BELOW -> MusicPanelSpot(x, y + h, side)
            MusicPanelSide.ABOVE -> MusicPanelSpot(x, (y - h).coerceAtLeast(0), side)
        }
    }
}
