package com.bydmate.bricks

const val LAYOUT_VERSION = 2
const val STANDARD_DESIGN = "standard"

data class CellRect(val col: Int, val row: Int, val w: Int, val h: Int)

enum class BrickSize(val w: Int, val h: Int) { S(3, 2), M(4, 3), L(6, 4) }

/** The size whose w x h equals the rect exactly; null for any other rect. */
fun sizeOf(r: CellRect): BrickSize? = BrickSize.entries.firstOrNull { it.w == r.w && it.h == r.h }

/** Same top-left corner, new size. */
fun CellRect.withSize(s: BrickSize): CellRect = CellRect(col, row, s.w, s.h)

/** Sizes by |w-sw|+|h-sh| ascending; ties go to the smaller area. */
fun snapOrder(w: Int, h: Int): List<BrickSize> =
    BrickSize.entries.sortedWith(compareBy({ kotlin.math.abs(w - it.w) + kotlin.math.abs(h - it.h) }, { it.w * it.h }))

data class Thresholds(val warn: Double?, val alarm: Double?, val above: Boolean = true)

data class BrickSettings(
    val metrics: List<String> = emptyList(),
    val hero: String? = null,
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
