package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

class BrickContentTest {
    private val bat = BrickTypes.byId("battery")!!
    @Test fun groupViewsHaveGraphsNoGauge() {
        assertEquals(listOf("number", "graph5", "graph15", "graph60", "bar", "ring"), groupViews(Metrics.byKey("bat.power")!!))
        assertEquals(listOf("number"), groupViews(Metrics.byKey("climate.ac")!!))
    }
    @Test fun singleSmallHasNoGraphs() = assertEquals(listOf("number", "gauge", "bar", "ring"), singleViewsFor(Metrics.byKey("bat.soc")!!, BrickSize.S))
    @Test fun groupViewDefaultsAndFallbacks() {
        assertEquals(VIEW_RING, groupView(BrickSettings(), bat, "bat.soc", BrickSize.M))
        assertEquals(VIEW_GRAPH15, groupView(BrickSettings(), bat, "bat.power", BrickSize.L))
        assertEquals(VIEW_NUMBER, groupView(BrickSettings(), bat, "bat.power", BrickSize.S))
        assertEquals(VIEW_NUMBER, groupView(BrickSettings(views = mapOf("bat.power" to VIEW_GAUGE)), bat, "bat.power", BrickSize.M))
    }
    @Test fun graphKeysOfTemplates() {
        assertEquals(setOf("bat.power", "phev.rpm"), graphKeys(Templates.default(true), isPhev = true))
        assertEquals(setOf("bat.power"), graphKeys(Templates.default(true), isPhev = false))
        assertEquals(setOf("bat.power", "climate.compressor"), graphKeys(Templates.default(false), isPhev = false))
    }
    @Test fun graphKeysSingles() {
        fun single(r: CellRect, key: String, view: String) = BrickLayout(pages = listOf(BrickPage("p", listOf(
            BrickInstance("s", "single", STANDARD_DESIGN, r, BrickSettings(listOf(key), views = mapOf(key to view)))))))
        assertEquals(setOf("bat.power"), graphKeys(single(CellRect(0, 0, 4, 3), "bat.power", VIEW_GRAPH15), true))
        assertEquals(emptySet<String>(), graphKeys(single(CellRect(0, 0, 3, 2), "bat.power", VIEW_GRAPH15), true))
        assertEquals(emptySet<String>(), graphKeys(single(CellRect(0, 0, 4, 3), "trip.consumption", VIEW_GRAPH15), true))
    }
}
