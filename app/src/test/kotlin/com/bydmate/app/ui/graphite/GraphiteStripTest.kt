package com.bydmate.app.ui.graphite

import androidx.compose.foundation.layout.Arrangement
import org.junit.Assert.assertEquals
import org.junit.Test

/** fork (2026-12-12): a strip's items run from the block's left edge to its right one. */
class GraphiteStripTest {
    @Test fun firstLeftLastRightTheRestCentred() {
        assertEquals(Arrangement.Start, stripArrangement(0, 3))
        assertEquals(Arrangement.Center, stripArrangement(1, 3))
        assertEquals(Arrangement.End, stripArrangement(2, 3))
        assertEquals(Arrangement.Start, stripArrangement(0, 1))
        assertEquals(Arrangement.End, stripArrangement(1, 2))
    }
}
