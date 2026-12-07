package com.bydmate.app.ui.home.bricks

import com.bydmate.app.ui.home.common.K
import com.bydmate.bricks.BrickSize
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Font sizes (sp) of a group cell: its label, its value, and the least the value may shrink to. */
internal data class CellFonts(val labelSp: Float, val valueSp: Float, val minValueSp: Float)

private const val LINE = 1.25f
private const val LABEL_SHARE = 0.30f
private const val HERO_LABEL_MAX = 26f
private const val SMALL_LABEL_MAX = 22f
private const val HERO_VALUE_MAX = 72f
private const val SMALL_VALUE_MAX = 30f
private const val MIN_VALUE = 12f
private const val MIN_LABEL = 8f
private const val MIN_RATIO = 1.2f

/** The fonts of a cell [heightDp] tall: the value never drops below the label. */
internal fun cellFonts(heightDp: Float, hero: Boolean): CellFonts {
    val labelMax = (if (hero) HERO_LABEL_MAX else SMALL_LABEL_MAX) * K
    val label = (heightDp * LABEL_SHARE / LINE).coerceIn(MIN_LABEL, labelMax)
    val value = ((heightDp - label * LINE) / LINE).coerceIn(MIN_VALUE, if (hero) HERO_VALUE_MAX else SMALL_VALUE_MAX)
    val minValue = max(MIN_VALUE, label * MIN_RATIO).coerceAtMost(value)
    return CellFonts(label, value, minValue)
}

/** Share of a graph cell's height, after its label, that its value takes; the sparkline gets the rest. */
internal const val GRAPH_VALUE_SHARE = 0.5f

/**
 * The fonts of a graph cell [heightDp] tall: the label is the plain cell's label (so it matches the other
 * cells of its row); only the value and the sparkline share what is left under it.
 */
internal fun graphCellFonts(heightDp: Float, hero: Boolean): CellFonts {
    val label = cellFonts(heightDp, hero).labelSp
    val rest = (heightDp - label * LINE).coerceAtLeast(0f)
    val value = (rest * GRAPH_VALUE_SHARE / LINE).coerceIn(MIN_VALUE, if (hero) HERO_VALUE_MAX else SMALL_VALUE_MAX)
    val minValue = max(MIN_VALUE, label * MIN_RATIO).coerceAtMost(value)
    return CellFonts(label, value, minValue)
}

/** The heights of a group's hero, graph strip and small-cell rows out of [totalDp]. */
internal data class RowSplit(val hero: Float, val graph: Float, val small: Float)

internal fun rowSplit(totalDp: Float, size: BrickSize, graph: Boolean): RowSplit {
    val (h, g, s) = when (size) {
        // One line: the whole height is the line; there are no rows.
        BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1, BrickSize.C5x1 -> Triple(1f, 0f, 0f)
        BrickSize.S, BrickSize.C4x2 -> Triple(0.58f, 0f, 0.42f)
        BrickSize.C3x3 -> Triple(0.34f, 0f, 0.22f)
        BrickSize.M -> Triple(0.40f, 0f, 0.30f)
        BrickSize.C3x4 -> if (graph) Triple(0.26f, 0.20f, 0.18f) else Triple(0.24f, 0f, 0.19f)
        BrickSize.C4x4, BrickSize.L, BrickSize.C12x6 -> if (graph) Triple(0.30f, 0.26f, 0.22f) else Triple(0.28f, 0f, 0.24f)
    }
    return RowSplit(h * totalDp, g * totalDp, s * totalDp)
}

private const val MIN_LINE_VALUE = 12f
private const val LINE_VALUE_MAX = 56f
private const val LINE_LABEL_RATIO = 0.5f
/** The least a one-line label shrinks to (sp). */
internal const val MIN_LINE_LABEL = 10f
private const val LINE_LABEL_MAX = 22f

/**
 * The fonts (sp) of a one-line value [heightDp] tall (1×1, 2×1, 3×1): the value fills the line (12..56 sp),
 * the label is half of it (10..22 sp).
 */
internal fun lineFonts(heightDp: Float): CellFonts {
    val value = (heightDp / LINE).coerceIn(MIN_LINE_VALUE, LINE_VALUE_MAX)
    val label = (value * LINE_LABEL_RATIO).coerceIn(MIN_LINE_LABEL, LINE_LABEL_MAX)
    return CellFonts(label, value, MIN_LINE_VALUE)
}

private const val MIN_COL_DP = 96f
private const val COL_GAP_DP = 16f

/** Columns of small cells: [wanted], capped so each column is at least 96 dp wide. */
internal fun columnsFor(widthDp: Float, wanted: Int): Int =
    max(1, min(wanted, floor((widthDp + COL_GAP_DP) / (MIN_COL_DP + COL_GAP_DP)).toInt()))
