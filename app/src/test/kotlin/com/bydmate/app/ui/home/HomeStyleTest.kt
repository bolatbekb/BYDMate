package com.bydmate.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test

class HomeStyleTest {
    @Test fun idsRoundTrip() {
        for (s in HomeStyle.entries) assertSame(s, HomeStyle.fromId(s.id))
    }

    @Test fun unknownIsStandard() {
        assertSame(HomeStyle.STANDARD, HomeStyle.fromId(null))
        assertSame(HomeStyle.STANDARD, HomeStyle.fromId("radio"))
    }

    @Test fun theRemovedStacksOpenGraphite() {
        assertSame(HomeStyle.GRAPHITE, HomeStyle.fromId("hybrid"))
        assertSame(HomeStyle.GRAPHITE, HomeStyle.fromId("cdrive"))
    }

    @Test fun removedStacksAreGone() {
        assertEquals(listOf("standard", "kenwood", "onkyo", "graphite", "layers", "bricks"), HomeStyle.entries.map { it.id })
    }

    @Test fun bricksKeepsTheBottomBar() = assertFalse(drawsOwnTabs(HomeStyle.BRICKS))
}
