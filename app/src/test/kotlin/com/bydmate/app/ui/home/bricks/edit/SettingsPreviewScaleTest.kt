package com.bydmate.app.ui.home.bricks.edit

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The settings panel's preview (car 2026-12-11: the 6×6 map tile's preview filled the panel, its switches below the
 * edge): it fits the panel's width and at most [PREVIEW_MAX_SHARE] of its height, never drawn bigger than the brick.
 */
class SettingsPreviewScaleTest {
    @Test fun aSmallBrickKeepsItsSize() = assertEquals(1f, previewScale(boxW = 300f, boxH = 150f, maxW = 470f, maxH = 400f), 0.001f)

    @Test fun aWideBrickFitsTheWidth() = assertEquals(470f / 1236f, previewScale(boxW = 1236f, boxH = 482f, maxW = 470f, maxH = 400f), 0.001f)

    @Test fun aTallBrickFitsTheHeightShare() {
        // the map tile 6×6 (618 × 482 dp) in a 470 dp wide, 416 dp high panel: the height decides
        val s = previewScale(boxW = 618f, boxH = 482f, maxW = 470f, maxH = 416f * PREVIEW_MAX_SHARE)
        assertEquals(416f * PREVIEW_MAX_SHARE / 482f, s, 0.001f)
        assertEquals(true, 482f * s <= 416f * PREVIEW_MAX_SHARE + 0.01f)
    }

    @Test fun anUnknownSizeIsDrawnAsIs() = assertEquals(1f, previewScale(boxW = 0f, boxH = 0f, maxW = 470f, maxH = 400f), 0.001f)
}
