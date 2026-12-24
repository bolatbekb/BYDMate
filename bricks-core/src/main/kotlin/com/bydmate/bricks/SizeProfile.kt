package com.bydmate.bricks

/** How many views a single-value brick offers at a size (the size-half of [singleViewsFor]). */
enum class SingleViewScope { NUMBER_ONLY, NUMBER_PLUS_GRAPHS, NO_GRAPHS, ALL }

/**
 * Everything the shared layout engine needs to know about one [BrickSize], in one place. Adding a size is
 * one new row in [profileOf] (the single exhaustive `when` — the compiler then forces every field to be
 * filled). The common metric tiles read `size.profile.<field>` instead of each repeating a `when (size)`.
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
)

/** The profile of [size]; the one place a new [BrickSize] must be described. */
@Suppress("CyclomaticComplexMethod") // one row per size by design — the single exhaustive size table
fun profileOf(size: BrickSize): SizeProfile = when (size) {
    BrickSize.C1x1 -> SizeProfile(
        SizeShape.TINY, graphRoom = false, graphSlot = false,
        SizePlan(1, 0, false), SizePlan(1, 0, false), Triple(1f, 0f, 0f), Triple(1f, 0f, 0f),
        SingleViewScope.NUMBER_ONLY, groupForceNumber = true, groupNonGraphToNumber = false,
        singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    // suspension-only tall 1×2 (BrickTypes.DISUS draws it itself; this profile is just the fallback)
    BrickSize.C1x2 -> SizeProfile(
        SizeShape.TALL, graphRoom = false, graphSlot = false,
        SizePlan(1, 0, false), SizePlan(1, 0, false), Triple(1f, 0f, 0f), Triple(1f, 0f, 0f),
        SingleViewScope.NUMBER_ONLY, groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    BrickSize.C2x1 -> SizeProfile(
        SizeShape.ROW, graphRoom = false, graphSlot = false,
        SizePlan(1, 0, false), SizePlan(1, 0, false), Triple(1f, 0f, 0f), Triple(1f, 0f, 0f),
        SingleViewScope.NUMBER_ONLY, groupForceNumber = true, groupNonGraphToNumber = false,
        singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    BrickSize.C3x1 -> SizeProfile(
        SizeShape.ROW, graphRoom = true, graphSlot = true,
        SizePlan(1, 1, false), SizePlan(1, 0, true), Triple(1f, 0f, 0f), Triple(1f, 0f, 0f),
        SingleViewScope.NUMBER_PLUS_GRAPHS, groupForceNumber = false, groupNonGraphToNumber = true,
        singleShowRange = false, singleWideValue = true, weatherRowCondition = true, playerWide = true,
    )
    BrickSize.C5x1 -> SizeProfile(
        SizeShape.ROW, graphRoom = false, graphSlot = false,
        SizePlan(1, 1, false), SizePlan(1, 0, true), Triple(1f, 0f, 0f), Triple(1f, 0f, 0f),
        SingleViewScope.ALL, groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    BrickSize.S -> SizeProfile(
        SizeShape.BOX, graphRoom = false, graphSlot = false,
        SizePlan(2, 1, false), SizePlan(2, 1, false), Triple(0.58f, 0f, 0.42f), Triple(0.58f, 0f, 0.42f),
        SingleViewScope.NO_GRAPHS, groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    BrickSize.C4x2 -> SizeProfile(
        SizeShape.BOX, graphRoom = false, graphSlot = false,
        SizePlan(3, 1, false), SizePlan(3, 1, false), Triple(0.58f, 0f, 0.42f), Triple(0.58f, 0f, 0.42f),
        SingleViewScope.NO_GRAPHS, groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    BrickSize.C3x3 -> SizeProfile(
        SizeShape.TALL, graphRoom = true, graphSlot = false,
        SizePlan(1, 3, false), SizePlan(1, 3, false), Triple(0.34f, 0f, 0.22f), Triple(0.34f, 0f, 0.22f),
        SingleViewScope.ALL, groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    BrickSize.M -> SizeProfile(
        SizeShape.BOX, graphRoom = true, graphSlot = false,
        SizePlan(2, 2, false), SizePlan(2, 2, false), Triple(0.40f, 0f, 0.30f), Triple(0.40f, 0f, 0.30f),
        SingleViewScope.ALL, groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    BrickSize.C3x4 -> SizeProfile(
        SizeShape.TALL, graphRoom = true, graphSlot = true,
        SizePlan(1, 4, false), SizePlan(1, 3, true, graphLast = true), Triple(0.24f, 0f, 0.19f), Triple(0.26f, 0.20f, 0.18f),
        SingleViewScope.ALL, groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    BrickSize.C4x4 -> SizeProfile(
        SizeShape.BOX, graphRoom = true, graphSlot = true,
        SizePlan(2, 3, false), SizePlan(2, 2, true, graphLast = true), Triple(0.28f, 0f, 0.24f), Triple(0.30f, 0.26f, 0.22f),
        SingleViewScope.ALL, groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = true, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    BrickSize.L -> SizeProfile(
        SizeShape.BOX, graphRoom = true, graphSlot = true,
        SizePlan(3, 3, false), SizePlan(3, 2, true), Triple(0.28f, 0f, 0.24f), Triple(0.30f, 0.26f, 0.22f),
        SingleViewScope.ALL, groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = true, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
    BrickSize.C12x6, BrickSize.C6x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C7x6, BrickSize.C8x6 -> SizeProfile(
        SizeShape.BOX, graphRoom = true, graphSlot = false,
        SizePlan(3, 3, false), SizePlan(3, 2, true), Triple(0.28f, 0f, 0.24f), Triple(0.30f, 0.26f, 0.22f),
        SingleViewScope.ALL, groupForceNumber = false, groupNonGraphToNumber = false,
        singleShowRange = false, singleWideValue = false, weatherRowCondition = false, playerWide = false,
    )
}

/** The [SizeProfile] of this size. */
val BrickSize.profile: SizeProfile get() = profileOf(this)
