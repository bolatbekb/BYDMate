package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

class ButtonsTest {
    private val tabs = listOf("tech_panel", "trips", "charges", "automation", "settings")
    @Test fun missingMeansAllTabs() = assertEquals(tabs.map { ButtonRef.Tab(it) }, Buttons.parse(emptyMap(), tabs))
    @Test fun parsesAndDropsJunk() = assertEquals(listOf(ButtonRef.Tab("trips"), ButtonRef.App("com.a.b")),
        Buttons.parse(mapOf("buttons" to "tab:trips,app:com.a.b,tab:nope,junk"), tabs))
    @Test fun emptyMeansNone() = assertEquals(emptyList<ButtonRef>(), Buttons.parse(mapOf("buttons" to ""), tabs))
    @Test fun roundTrip() = listOf(ButtonRef.App("x.y"), ButtonRef.Tab("trips")).let { assertEquals(it, Buttons.parse(mapOf("buttons" to Buttons.encode(it)), tabs)) }
    @Test fun capacityAndGrid() {
        assertEquals(listOf(1, 2, 3, 5, 2, 3, 4, 6, 6, 9, 12), BrickSize.entries.map(Buttons::capacity))
        assertEquals(listOf(1 to 1, 2 to 1, 3 to 1, 5 to 1, 2 to 1, 3 to 1, 2 to 2, 3 to 2, 2 to 3, 3 to 3, 4 to 3), BrickSize.entries.map(Buttons::grid))
    }
    @Test fun moveSwapsAndClamps() {
        val l = listOf(ButtonRef.Tab("a"), ButtonRef.Tab("b"))
        assertEquals(l.reversed(), Buttons.move(l, 0, 1)); assertEquals(l, Buttons.move(l, 0, -1))
    }
}
