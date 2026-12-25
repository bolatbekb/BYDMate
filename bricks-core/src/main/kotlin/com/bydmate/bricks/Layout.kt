package com.bydmate.bricks

const val LAYOUT_VERSION = 2
const val STANDARD_DESIGN = "standard"

/**
 * The dial designs a tachometer brick (speedo / engine / motors) may wear; [STANDARD_DESIGN] is the
 * classic ticked face. Any other brick knows only [STANDARD_DESIGN]. See the dial renderer in
 * `ui/home/bricks/Tachometer.kt` and the picker in the edit settings panel.
 */
const val DIAL_MINIMAL = "dialMinimal"
const val DIAL_ARC = "dialArc"
const val DIAL_GAUGE = "dialGauge"
const val DIAL_NEON = "dialNeon"

/**
 * The tyres brick's fork designs ([STANDARD_DESIGN] stays its car-top schematic); see
 * `ui/home/bricks/SchemaBrick.kt`. [TYRES_GRID] is the heat 2×2, [TYRES_STATUS] leads with «всё ли в
 * порядке?», [TYRES_SEGMENTS] is one big number over a four-segment wheel bar.
 */
const val TYRES_GRID = "tyresGrid"
const val TYRES_STATUS = "tyresStatus"
const val TYRES_SEGMENTS = "tyresSegments"

data class CellRect(val col: Int, val row: Int, val w: Int, val h: Int)

/** Twelve sizes by area (M before 3x4 on equal area); "C" = cells, w columns x h rows. */
enum class BrickSize(val w: Int, val h: Int) {
    C1x1(1, 1), C2x1(2, 1), C3x1(3, 1), C5x1(5, 1), C6x1(6, 1), S(3, 2), C4x2(4, 2), C3x3(3, 3), M(4, 3), C3x4(3, 4), C4x4(4, 4), L(6, 4),

    /** A tall 1×2 cell: only the suspension tile (BrickTypes.DISUS) takes it; kept out of [COMMON]. */
    C1x2(1, 2),

    /** The whole page: only the cluster (BrickTypes.CLUSTER) takes it; every other type takes [COMMON]. */
    C12x6(12, 6),

    /** Full-height app tiles: only BrickTypes.NAV_MAP (the app tile) takes them — 4 to 8 columns wide, the driver's pick. */
    C4x6(4, 6),
    C5x6(5, 6),
    C6x6(6, 6),
    C7x6(7, 6),
    C8x6(8, 6),
    ;

    companion object {
        /** The app tile's sizes (BrickTypes.NAV_MAP): the page's full height, 4 to 8 columns. */
        val APP_TILE: List<BrickSize> get() = SizeRule(setOf(SizeForm.PAGE), minW = 4, maxW = 8).sizes

        /** What a brick type takes unless it says otherwise ([SizeRule.COMMON]): no column, no page. */
        val COMMON: List<BrickSize> get() = SizeRule.COMMON.sizes
    }
}

/** "w×h" with U+00D7, the same in every language. */
val BrickSize.label: String get() = "${w}\u00D7${h}"

/** The sizes [typeId] may take: its own list; an unknown type takes [BrickSize.COMMON] (never the whole page). */
fun allowedSizes(typeId: String): List<BrickSize> = BrickTypes.byId(typeId)?.sizes ?: BrickSize.COMMON

/** The sizes a brick of [typeId] with [settings] may take now: «Климат: кнопки» goes to 1×1 / 2×1 only with that few keys. */
fun allowedSizes(typeId: String, settings: BrickSettings): List<BrickSize> {
    val all = allowedSizes(typeId)
    return if (typeId == BrickTypes.CLIMATE_KEYS) ClimateKeysChoice.sizesFor(all, ClimateKeysChoice.read(settings.extra).size) else all
}

/** The settings a brick of [typeId] added from the catalog at [size] starts with (a small «Климат: кнопки» — its keys). */
fun startSettings(typeId: String, size: BrickSize): BrickSettings =
    if (typeId == BrickTypes.CLIMATE_KEYS) BrickSettings(extra = ClimateKeysChoice.startFor(size)) else BrickSettings()

/** The size whose w x h equals the rect exactly; null for any other rect. */
fun sizeOf(r: CellRect): BrickSize? = BrickSize.entries.firstOrNull { it.w == r.w && it.h == r.h }

/** How a size reads: TINY 1×1, ROW a row, TALL a column or a box up to 3 wide and from 3 tall, BOX any other. */
enum class SizeShape { TINY, ROW, BOX, TALL }

val BrickSize.shape: SizeShape get() = profile.shape

/** Whether a graph fits (see [SizeProfile.graphRoom]): not at 1x1, 2x1, 5x1, S and 4x2. */
fun graphRoom(size: BrickSize): Boolean = size.profile.graphRoom

/** Same top-left corner, new size. */
fun CellRect.withSize(s: BrickSize): CellRect = CellRect(col, row, s.w, s.h)

/** A corner of a brick: the handle dragged, or the anchor that stays put (the opposite one). */
enum class Corner(val left: Boolean, val top: Boolean) {
    TOP_LEFT(true, true), TOP_RIGHT(false, true), BOTTOM_LEFT(true, false), BOTTOM_RIGHT(false, false);

    val opposite: Corner get() = entries.first { it.left != left && it.top != top }
}

/** A corner drag's outline: the [size] shown, and whether the size nearest to the finger was [blocked]. */
data class AnchoredSnap(val size: BrickSize, val blocked: Boolean)

/** The [allowed] sizes by |w-sw|+|h-sh| ascending; ties go to the smaller area, then enum order. */
fun snapOrder(w: Int, h: Int, allowed: Collection<BrickSize> = BrickSize.COMMON): List<BrickSize> =
    BrickSize.entries.filter { it in allowed }
        .sortedWith(
            compareBy(
                { kotlin.math.abs(w - it.w) + kotlin.math.abs(h - it.h) },
                // an equal step: a wide row loses (dragging a box to 6×3 stays a box, 4×3), then the smaller
                { if (it.form == SizeForm.ROW && it.w > ROW_MAX_W) 1 else 0 },
                { it.w * it.h },
            ),
        )

data class Thresholds(val warn: Double?, val alarm: Double?, val above: Boolean = true)

data class BrickSettings(
    val metrics: List<String> = emptyList(),
    val hero: String? = null,
    /** The second main metric, shown large beside the first where the size has room ([SizeProfile.heroSlots]). */
    val hero2: String? = null,
    val views: Map<String, String> = emptyMap(),
    val thresholds: Map<String, Thresholds> = emptyMap(),
    val title: String? = null,
    val extra: Map<String, String> = emptyMap(),
)

data class BrickInstance(
    val id: String,
    val typeId: String,
    val designId: String,
    val rect: CellRect,
    val settings: BrickSettings = BrickSettings(),
)

data class BrickPage(val id: String, val bricks: List<BrickInstance>)

data class BrickLayout(val version: Int = LAYOUT_VERSION, val pages: List<BrickPage>)
