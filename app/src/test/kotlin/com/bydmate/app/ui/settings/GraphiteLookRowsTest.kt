package com.bydmate.app.ui.settings

import com.bydmate.app.ui.home.HomeStyle
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * fork: Settings › Внешний вид. «Оформление» (type, material, relief, 2.5D edges) shows always, for any scheme and home
 * (owner 2026-12-09); «Плеер слева» moves the Graphite home's player only.
 */
class GraphiteLookRowsTest {
    @Test fun mediaLeftShowsWithTheGraphiteHomeOnly() {
        assertEquals(setOf(HomeStyle.GRAPHITE), HomeStyle.entries.filter { mediaLeftShown(it) }.toSet())
    }
}
