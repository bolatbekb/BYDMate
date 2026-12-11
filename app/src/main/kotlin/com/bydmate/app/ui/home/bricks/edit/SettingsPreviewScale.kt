package com.bydmate.app.ui.home.bricks.edit

/** The preview's share of the settings panel's height at most (car 2026-12-11: the 6×6 map tile's preview hid its switches). */
internal const val PREVIEW_MAX_SHARE = 0.45f

/** The preview's scale: the brick ([boxW]×[boxH] dp) fits [maxW]×[maxH], never drawn bigger than it is; unknown size as is. */
internal fun previewScale(boxW: Float, boxH: Float, maxW: Float, maxH: Float): Float =
    if (boxW <= 0f || boxH <= 0f) 1f else minOf(1f, maxW / boxW, maxH / boxH)
