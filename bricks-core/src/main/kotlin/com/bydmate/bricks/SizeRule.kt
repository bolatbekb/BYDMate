package com.bydmate.bricks

/**
 * The form of a size, from its width and height: one cell, a row (height 1), a column (width 1), a box (from 2×2), or
 * the page's full height ([PAGE_ROWS] rows). The tiles read the form and the width/height, never a list of sizes.
 */
enum class SizeForm { CELL, ROW, COLUMN, BOX, PAGE }

/** How big a size is, by its cells: S up to 3 (1×1, 2×1, 3×1, 1×2), M 4…9 (5×1, 3×2, 4×2, 3×3), L from 10. */
enum class SizeScale { S, M, L }

/** The page's rows: a size this tall is a [SizeForm.PAGE]. */
const val PAGE_ROWS = 6

private const val SCALE_S_MAX = 3
private const val SCALE_M_MAX = 9

val BrickSize.form: SizeForm get() = when {
    h >= PAGE_ROWS -> SizeForm.PAGE
    w == 1 && h == 1 -> SizeForm.CELL
    h == 1 -> SizeForm.ROW
    w == 1 -> SizeForm.COLUMN
    else -> SizeForm.BOX
}

val BrickSize.cells: Int get() = w * h

val BrickSize.scale: SizeScale get() = when {
    cells <= SCALE_S_MAX -> SizeScale.S
    cells <= SCALE_M_MAX -> SizeScale.M
    else -> SizeScale.L
}

/**
 * Which sizes a tile takes, as a rule rather than a list: its forms, the width and height bounds, and whether a box may
 * be taller than wide. A new [BrickSize] the rule lets through reaches the tile with no change to it.
 */
data class SizeRule(
    val forms: Set<SizeForm>,
    val minW: Int = 1,
    val minH: Int = 1,
    val maxW: Int = Int.MAX_VALUE,
    val maxH: Int = Int.MAX_VALUE,
    /** A box no taller than wide (a row of keys keeps its row). */
    val notTallerThanWide: Boolean = false,
    /** Exactly these sizes (a tile drawn for its own few sizes); the bounds above are not read. */
    val only: List<BrickSize>? = null,
) {
    fun accepts(s: BrickSize): Boolean {
        only?.let { return s in it }
        return s.form in forms && s.w in minW..maxW && s.h in minH..maxH && !(notTallerThanWide && s.h > s.w)
    }

    /** The sizes the rule takes: [only] as given, else in the list's order. */
    val sizes: List<BrickSize> get() = only ?: BrickSize.entries.filter(::accepts)

    companion object {
        /** Any cell, row or box below the page's height: what a tile takes unless it says otherwise. */
        val COMMON = SizeRule(setOf(SizeForm.CELL, SizeForm.ROW, SizeForm.BOX))

        /** The whole page. */
        val WHOLE_PAGE = SizeRule(setOf(SizeForm.PAGE), minW = 12)

        fun only(vararg sizes: BrickSize) = SizeRule(emptySet(), only = sizes.toList())
    }
}
