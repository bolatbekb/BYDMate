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

    // The homes retired for their bricks (owner 2026-12-10), and the stacks once moved to Graphite, open «Моя панель».
    @Test fun theRetiredHomesOpenMyPanel() {
        for (id in listOf("graphite", "layers", "hybrid", "cdrive")) assertSame(id, HomeStyle.BRICKS, HomeStyle.fromId(id))
    }

    @Test fun theListHasNoRetiredHome() {
        assertEquals(listOf("standard", "kenwood", "onkyo", "bricks"), HomeStyle.entries.map { it.id })
    }

    @Test fun bricksKeepsTheBottomBar() = assertFalse(drawsOwnTabs(HomeStyle.BRICKS))
}
