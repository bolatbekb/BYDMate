package com.bydmate.bricks

/**
 * The blocks of the «Graphite» brick (the Graphite home as a brick, owner 2026-12-09). The [tall] ones take the
 * tall places of the home's grid (range, trips with the period, player), the others the low ones (climate,
 * gallery, weather, current trip), three of the four. [id] is stored.
 */
enum class GrBlock(val id: String, val tall: Boolean) {
    RANGE("range", true),
    ENERGY("trips", true),
    MEDIA("player", true),
    CLIMATE("climate", false),
    GALLERY("gallery", false),
    WEATHER("weather", false),
    TRIP("trip", false),
    ;

    companion object {
        val TALL: List<GrBlock> = entries.filter { it.tall }
        val LOW: List<GrBlock> = entries.filter { !it.tall }

        fun byId(id: String): GrBlock? = entries.firstOrNull { it.id == id }
    }
}

/**
 * A place on the Graphite grid: three columns of two. The side columns have the tall place on top, the centre
 * one below. [column] is 0 (left), 1 (centre), 2 (right).
 */
enum class GrSlot(val column: Int, val top: Boolean) {
    LEFT_TOP(0, true), CENTRE_TOP(1, true), RIGHT_TOP(2, true),
    LEFT_BOTTOM(0, false), CENTRE_BOTTOM(1, false), RIGHT_BOTTOM(2, false),
    ;

    /** Whether a tall block stands here: the top of a side column, the bottom of the centre. */
    val tall: Boolean get() = top == (column != 1)

    companion object {
        val TOP_ROW = listOf(LEFT_TOP, CENTRE_TOP, RIGHT_TOP)
        val BOTTOM_ROW = listOf(LEFT_BOTTOM, CENTRE_BOTTOM, RIGHT_BOTTOM)
    }
}

/** The blocks by column: [tall] and [low] hold three each, left to right, each group without a repeat. */
data class GraphiteTile(val tall: List<GrBlock>, val low: List<GrBlock>) {

    operator fun get(slot: GrSlot): GrBlock = (if (slot.tall) tall else low)[slot.column]

    /**
     * [block] at [slot]: a block shown in another place of the group swaps with the one here, the hidden low block
     * replaces it; a block of the other group never lands (no change).
     */
    fun choose(slot: GrSlot, block: GrBlock): GraphiteTile {
        if (block.tall != slot.tall) return this
        val list = (if (slot.tall) tall else low).toMutableList()
        val was = list.indexOf(block)
        if (was >= 0) list[was] = list[slot.column]
        list[slot.column] = block
        return if (slot.tall) copy(tall = list) else copy(low = list)
    }

    /** [extra] with this choice written over the old one; other keys stay. */
    fun write(extra: Map<String, String>): Map<String, String> =
        extra + (KEY_TALL to tall.joinToString(",") { it.id }) + (KEY_LOW to low.joinToString(",") { it.id })

    /** Whether the weather block is shown (the forecast is fetched only then). */
    val showsWeather: Boolean get() = GrBlock.WEATHER in low

    companion object {
        const val KEY_TALL = "grTall"
        const val KEY_LOW = "grLow"

        /** The Graphite home: range, trips, player; climate, gallery, trip. */
        val DEFAULT = GraphiteTile(listOf(GrBlock.RANGE, GrBlock.ENERGY, GrBlock.MEDIA), listOf(GrBlock.CLIMATE, GrBlock.GALLERY, GrBlock.TRIP))

        /**
         * The retired Graphite home's two switches as the brick's choice (owner 2026-12-10): «Плеер слева» swaps the
         * player and the range card, «Погода вместо фото» puts the weather in the gallery's place.
         */
        fun fromHome(mediaLeft: Boolean, weatherCard: Boolean): GraphiteTile = GraphiteTile(
            if (mediaLeft) listOf(GrBlock.MEDIA, GrBlock.ENERGY, GrBlock.RANGE) else DEFAULT.tall,
            if (weatherCard) listOf(GrBlock.CLIMATE, GrBlock.WEATHER, GrBlock.TRIP) else DEFAULT.low,
        )

        /** The stored choice; a missing or broken group reads as that group's default, the other group stays. */
        fun read(extra: Map<String, String>): GraphiteTile = GraphiteTile(
            readGroup(extra[KEY_TALL], tall = true) ?: DEFAULT.tall,
            readGroup(extra[KEY_LOW], tall = false) ?: DEFAULT.low,
        )

        private fun readGroup(raw: String?, tall: Boolean): List<GrBlock>? {
            val blocks = raw?.split(',')?.map { GrBlock.byId(it.trim()) ?: return null } ?: return null
            val ok = blocks.size == 3 && blocks.toSet().size == 3 && blocks.all { it.tall == tall }
            return blocks.takeIf { ok }
        }
    }
}
