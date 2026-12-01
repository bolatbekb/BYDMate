package com.bydmate.bricks

const val LAYOUT_VERSION = 1
const val STANDARD_DESIGN = "standard"

data class CellRect(val col: Int, val row: Int, val w: Int, val h: Int)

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
