package com.bydmate.app.ui.home.layers

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Две энергии» on a page of «Моя панель»: the flat page of a 2560×1208 screen takes the compact layout (owner 2026-12-09). */
class LayersCompactTest {
    @Test fun a1208ScreensPageIsCompact() = assertTrue(layersCompact(2512f, 800f))

    @Test fun a1440ScreensPageKeepsTheThemesLayout() = assertFalse(layersCompact(2512f, 1050f))

    @Test fun noAreaIsNotCompact() = assertFalse(layersCompact(0f, 0f))
}
