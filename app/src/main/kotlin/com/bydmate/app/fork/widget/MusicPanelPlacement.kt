package com.bydmate.app.fork.widget

/** Where the player panel slides out of the widget card. */
enum class MusicPanelSide { RIGHT, LEFT, BELOW, ABOVE }

/** The panel's window: its top-left corner and the side it sits on. */
data class MusicPanelSpot(val x: Int, val y: Int, val side: MusicPanelSide)

/** The panel's look (owner 2026-12-27): a twin of the card beside it, or a low strip under/over it. */
enum class MusicPanelStyle(val key: String) {
    TWIN("twin"), STRIP("strip");

    /** The sides this look offers; the first is the default. */
    val sides: List<MusicPanelSidePref>
        get() = when (this) {
            TWIN -> listOf(MusicPanelSidePref.AUTO, MusicPanelSidePref.RIGHT, MusicPanelSidePref.LEFT)
            STRIP -> listOf(MusicPanelSidePref.BELOW, MusicPanelSidePref.ABOVE)
        }

    /** [side] if this look offers it, else this look's default. */
    fun sideOrDefault(side: MusicPanelSidePref?): MusicPanelSidePref = side?.takeIf { it in sides } ?: sides.first()

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: TWIN
    }
}

/** The side the driver picked; [AUTO] = where there is more room. */
enum class MusicPanelSidePref(val key: String) {
    AUTO("auto"), RIGHT("right"), LEFT("left"), BELOW("below"), ABOVE("above");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key }
    }
}

/** The card on screen: its top-left corner and size, screen pixels. */
data class CardBox(val x: Int, val y: Int, val w: Int, val h: Int)

/**
 * fork: the player panel beside the floating widget (owner 2026-12-21 mockup, 2026-12-27 looks): [panelW]×[panelH],
 * [gap] away from the card (the widget buttons' pocket gap). The twin opens on the picked side — or, on auto, a card in
 * the left half to the right, in the right half to the left — and takes the other side when the picked one has no room;
 * with no room beside, below or above. The strip sits below (or above) and takes the other one when it does not fit.
 * Below the card [pocket] is the row of widget buttons when they are out (0 when hidden): the panel steps under it.
 * Pure, so the choice is unit-tested. All values are screen pixels.
 */
object MusicPanelPlacement {
    /** Where the panel fits around the card: each side on its own. */
    private data class Room(val right: Boolean, val left: Boolean, val below: Boolean, val above: Boolean, val leftHalf: Boolean)

    @Suppress("LongParameterList") // the card's box, the panel's size, the gap, the pocket and the screen: one decision
    fun place(
        card: CardBox, panelW: Int, panelH: Int, screenW: Int, screenH: Int,
        side: MusicPanelSidePref, gap: Int = 0, pocket: Int = 0,
    ): MusicPanelSpot {
        val belowY = card.y + card.h + pocket + gap
        val room = Room(
            right = card.x + card.w + gap + panelW <= screenW,
            left = card.x - gap - panelW >= 0,
            below = belowY + panelH <= screenH,
            above = card.y - gap - panelH >= 0,
            leftHalf = card.x + card.w / 2 < screenW / 2,
        )
        return when (val chosen = choose(side, room)) {
            MusicPanelSide.RIGHT -> MusicPanelSpot(card.x + card.w + gap, card.y, chosen)
            MusicPanelSide.LEFT -> MusicPanelSpot(card.x - gap - panelW, card.y, chosen)
            MusicPanelSide.BELOW -> MusicPanelSpot(card.x, belowY.coerceAtMost((screenH - panelH).coerceAtLeast(0)), chosen)
            MusicPanelSide.ABOVE -> MusicPanelSpot(card.x, (card.y - gap - panelH).coerceAtLeast(0), chosen)
        }
    }

    private fun choose(side: MusicPanelSidePref, room: Room): MusicPanelSide = when (side) {
        MusicPanelSidePref.AUTO -> beside(if (room.leftHalf) MusicPanelSide.RIGHT else MusicPanelSide.LEFT, room)
        MusicPanelSidePref.RIGHT -> beside(MusicPanelSide.RIGHT, room)
        MusicPanelSidePref.LEFT -> beside(MusicPanelSide.LEFT, room)
        MusicPanelSidePref.BELOW -> if (room.below || !room.above) MusicPanelSide.BELOW else MusicPanelSide.ABOVE
        MusicPanelSidePref.ABOVE -> if (room.above || !room.below) MusicPanelSide.ABOVE else MusicPanelSide.BELOW
    }

    /** [first] beside the card if it fits, else the other side, else below (above when only that fits). */
    private fun beside(first: MusicPanelSide, room: Room): MusicPanelSide {
        fun fits(s: MusicPanelSide) = if (s == MusicPanelSide.RIGHT) room.right else room.left
        val other = if (first == MusicPanelSide.RIGHT) MusicPanelSide.LEFT else MusicPanelSide.RIGHT
        return when {
            fits(first) -> first
            fits(other) -> other
            room.below || !room.above -> MusicPanelSide.BELOW
            else -> MusicPanelSide.ABOVE
        }
    }

    /** The twin on auto: the card's own size. */
    @Suppress("LongParameterList")
    fun spot(x: Int, y: Int, w: Int, h: Int, screenW: Int, screenH: Int, gap: Int = 0): MusicPanelSpot =
        place(CardBox(x, y, w, h), w, h, screenW, screenH, MusicPanelSidePref.AUTO, gap)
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
