package com.bydmate.app.ui.home.bricks.edit

import androidx.annotation.StringRes
import com.bydmate.app.R
import com.bydmate.bricks.Collect
import com.bydmate.bricks.DIAL_ARC
import com.bydmate.bricks.DIAL_GAUGE
import com.bydmate.bricks.DIAL_MINIMAL
import com.bydmate.bricks.DIAL_NEON
import com.bydmate.bricks.MetricGroup
import com.bydmate.bricks.TYRES_GRID
import com.bydmate.bricks.TYRES_SEGMENTS
import com.bydmate.bricks.TYRES_STATUS
import com.bydmate.bricks.VIEW_BAR
import com.bydmate.bricks.VIEW_GAUGE
import com.bydmate.bricks.VIEW_GRAPH15
import com.bydmate.bricks.VIEW_GRAPH5
import com.bydmate.bricks.VIEW_GRAPH60
import com.bydmate.bricks.VIEW_RING
import com.bydmate.bricks.VIEW_TACHO

/** The name of a metric's view on its chip; an unknown view is a number. */
@StringRes
internal fun viewNameRes(view: String): Int = when (view) {
    VIEW_GRAPH5 -> R.string.bricks_view_graph5
    VIEW_GRAPH15 -> R.string.bricks_view_graph15
    VIEW_GRAPH60 -> R.string.bricks_view_graph60
    VIEW_GAUGE -> R.string.bricks_view_gauge
    VIEW_BAR -> R.string.bricks_view_bar
    VIEW_RING -> R.string.bricks_view_ring
    VIEW_TACHO -> R.string.bricks_view_tacho
    else -> R.string.bricks_view_number
}

/** The name of a dial face on its chip; an unknown design is the classic one. */
@StringRes
internal fun dialDesignNameRes(design: String): Int = when (design) {
    DIAL_MINIMAL -> R.string.bricks_dial_minimal
    DIAL_ARC -> R.string.bricks_dial_arc
    DIAL_GAUGE -> R.string.bricks_dial_gauge
    DIAL_NEON -> R.string.bricks_dial_neon
    else -> R.string.bricks_dial_classic
}

/** The name of a tyres view on its chip; the default is the car-top schematic. */
@StringRes
internal fun tyresViewNameRes(design: String): Int = when (design) {
    TYRES_GRID -> R.string.bricks_tyres_view_grid
    TYRES_STATUS -> R.string.bricks_tyres_view_status
    TYRES_SEGMENTS -> R.string.bricks_tyres_view_segments
    else -> R.string.bricks_tyres_view_schema
}

/** The header of a metric group in the single brick's list: its brick's title; DRIVE is «Движение». */
@StringRes
internal fun metricGroupRes(g: MetricGroup): Int = when (g) {
    MetricGroup.BATTERY -> R.string.bricks_title_battery
    MetricGroup.RANGE -> R.string.bricks_title_range
    MetricGroup.PHEV -> R.string.bricks_title_phev
    MetricGroup.CLIMATE -> R.string.bricks_title_climate
    MetricGroup.DRIVE -> R.string.bricks_group_drive
    MetricGroup.TYRES -> R.string.bricks_title_tyres
    MetricGroup.BODY -> R.string.bricks_title_body
    MetricGroup.CABIN -> R.string.bricks_title_cabin
    MetricGroup.TRIP -> R.string.bricks_title_trip
    MetricGroup.PERIOD -> R.string.bricks_title_period
    MetricGroup.HEALTH -> R.string.bricks_title_health
    MetricGroup.CHARGING -> R.string.bricks_title_charging
}

/** The note under a metric that shows only while its collection is on: where to turn it on. */
@StringRes
internal fun collectNoteRes(c: Collect): Int = when (c) {
    Collect.CELLS -> R.string.bricks_collect_cells
    Collect.DTC_SCAN -> R.string.bricks_collect_dtc
}
