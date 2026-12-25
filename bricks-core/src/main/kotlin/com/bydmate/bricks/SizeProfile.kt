package com.bydmate.bricks

/** How many views a single-value brick offers at a size (the size-half of [singleViewsFor]). */
enum class SingleViewScope { NUMBER_ONLY, NUMBER_PLUS_GRAPHS, NO_GRAPHS, ALL }

/**
 * Everything the shared layout engine needs to know about one [BrickSize], computed by [profileOf] from the size's
 * form, width and height. The common metric tiles read `size.profile.<field>`.
 * A tile with its own sub-element layout (the cluster; the tyres designs) keeps that layout itself (C).
 *
 * `planGraph`/`splitGraph` are the "a graph view is present" variants (the `when`s they replace took a flag);
 * the call site picks the variant. Values here are exactly what the old `when`s returned — behaviour is kept.
 */
data class SizeProfile(
    val shape: SizeShape,
    val graphRoom: Boolean,
    val graphSlot: Boolean,
    val planNoGraph: SizePlan,
    val planGraph: SizePlan,
    val splitNoGraph: Triple<Float, Float, Float>,
    val splitGraph: Triple<Float, Float, Float>,
    val singleViewScope: SingleViewScope,
    /** A group brick shows only a number here (TINY or 2×1). */
    val groupForceNumber: Boolean,
    /** At this size a non-graph view in a group downgrades to a number (3×1). */
    val groupNonGraphToNumber: Boolean,
    /** A single-value brick shows its range row here (L / 4×4). */
    val singleShowRange: Boolean,
    /** A single-value brick gives the value extra weight here (3×1). */
    val singleWideValue: Boolean,
    /** The weather brick lays its «now» as a row here (3×1). */
    val weatherRowCondition: Boolean,
    /** The player is wide here (3×1). */
    val playerWide: Boolean,
    /** How many main metrics a group shows large side by side: two in a box from 4 cells across. */
    val heroSlots: Int = 1,
)

/**
 * The profile of [size], from its form, width and height (the numbers are the tuned ones of the sizes we have):
 * - a short row (3–4 cells) is the one-line «wide» row with room for a graph; a long row (5+) shows every view but
 *   no graph; a row up to 2 cells, a cell and a column show only a number;
 * - a 2-row box: one row of small cells under the hero, no graphs;
 * - from 3 rows: columns grow with the width (1 to 3), the graph slot comes from 4 rows, the range row from 4×4.
 * A new size gets its profile from these rules; nothing here lists sizes.
 */
fun profileOf(size: BrickSize): SizeProfile {
    val w = size.w
    val h = size.h
    val form = size.form
    val shortRow = form == SizeForm.ROW && w in 3..4
    val numberOnly = form == SizeForm.CELL || form == SizeForm.COLUMN || (form == SizeForm.ROW && w <= 2)
    val shape = when {
        form == SizeForm.CELL -> SizeShape.TINY
        form == SizeForm.ROW -> SizeShape.ROW
        form == SizeForm.COLUMN || (w <= 3 && h >= 3) -> SizeShape.TALL
        else -> SizeShape.BOX
    }
    if (form != SizeForm.BOX && form != SizeForm.PAGE) {
        val plan = SizePlan(if (w > ROW_MAX_W) w - LONG_ROW_FIXED else 1, if (numberOnly) 0 else 1, false)
        val scope = when {
            numberOnly -> SingleViewScope.NUMBER_ONLY
            shortRow -> SingleViewScope.NUMBER_PLUS_GRAPHS
            else -> SingleViewScope.ALL
        }
        return SizeProfile(
            shape, graphRoom = shortRow, graphSlot = shortRow,
            plan, if (numberOnly) plan else SizePlan(1, 0, true), WHOLE, WHOLE, scope,
            groupForceNumber = form == SizeForm.CELL || (form == SizeForm.ROW && w <= 2), groupNonGraphToNumber = shortRow,
            singleShowRange = false, singleWideValue = shortRow, weatherRowCondition = shortRow, playerWide = shortRow,
        )
    }
    if (h <= 2) {
        val plan = SizePlan(w - 1, 1, false)
        return SizeProfile(
            shape, graphRoom = false, graphSlot = false, plan, plan, SPLIT_2ROWS, SPLIT_2ROWS, SingleViewScope.NO_GRAPHS,
            groupForceNumber = false, groupNonGraphToNumber = false,
            singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
            heroSlots = if (w >= TWO_HEROES_MIN_W) 2 else 1,
        )
    }
    val narrow = w <= 3
    val columns = (w - 2).coerceIn(1, MAX_COLUMNS)
    val rows = (h - if (columns > 1) 1 else 0).coerceAtMost(MAX_SMALL_ROWS)
    val noGraph = SizePlan(columns, rows, false)
    val box = form == SizeForm.BOX
    val graphSlot = box && h >= 4
    return SizeProfile(
        shape, graphRoom = true, graphSlot = graphSlot,
        noGraph, if (graphSlot) SizePlan(columns, rows - 1, true, graphLast = w <= 4) else noGraph,
        when {
            h == 3 -> if (narrow) SPLIT_3ROWS_NARROW else SPLIT_3ROWS
            narrow -> SPLIT_4ROWS_NARROW
            else -> SPLIT_4ROWS
        },
        when {
            h == 3 -> if (narrow) SPLIT_3ROWS_NARROW else SPLIT_3ROWS
            narrow -> SPLIT_4ROWS_NARROW_GRAPH
            else -> SPLIT_4ROWS_GRAPH
        },
        SingleViewScope.ALL,
        groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = box && w >= 4 && h >= 4, singleWideValue = false, weatherRowCondition = false, playerWide = false,
        heroSlots = if (w >= TWO_HEROES_MIN_W) 2 else 1,
    )
}

private const val MAX_COLUMNS = 3

/** A row wider than [ROW_MAX_W] gives the caption and the hero 4 cells; each further cell is a small value. */
private const val LONG_ROW_FIXED = 4

/** Two main metrics side by side need a box this wide. */
private const val TWO_HEROES_MIN_W = 4
private const val MAX_SMALL_ROWS = 4

// the hero's / the graph's / a small row's share of the height, as tuned for each band of sizes
private val WHOLE = Triple(1f, 0f, 0f)
private val SPLIT_2ROWS = Triple(0.58f, 0f, 0.42f)
private val SPLIT_3ROWS_NARROW = Triple(0.34f, 0f, 0.22f)
private val SPLIT_3ROWS = Triple(0.40f, 0f, 0.30f)
private val SPLIT_4ROWS_NARROW = Triple(0.24f, 0f, 0.19f)
private val SPLIT_4ROWS_NARROW_GRAPH = Triple(0.26f, 0.20f, 0.18f)
private val SPLIT_4ROWS = Triple(0.28f, 0f, 0.24f)
private val SPLIT_4ROWS_GRAPH = Triple(0.30f, 0.26f, 0.22f)

/** The [SizeProfile] of this size. */
val BrickSize.profile: SizeProfile get() = profileOf(this)
