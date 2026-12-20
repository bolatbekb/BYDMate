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
        // the PHEV tile shows the range forecast now (owner 2026-12-20), so the default layout no longer graphs phev.rpm
        assertEquals(setOf("bat.power"), graphKeys(Templates.default(true), isPhev = true))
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
    @Test fun trackedKeysKeepSavedGraphsWhileEditing() {
        fun single(r: CellRect, key: String, view: String) = BrickLayout(pages = listOf(BrickPage("p", listOf(
            BrickInstance("s", "single", STANDARD_DESIGN, r, BrickSettings(listOf(key), views = mapOf(key to view)))))))
        val saved = single(CellRect(0, 0, 4, 3), "bat.power", VIEW_GRAPH15)
        // Shrunk to S (no graph), shown as a number, or replaced by another graph: the saved graph stays tracked.
        val shrunk = single(CellRect(0, 0, 3, 2), "bat.power", VIEW_GRAPH15)
        val number = single(CellRect(0, 0, 4, 3), "bat.power", VIEW_NUMBER)
        val other = single(CellRect(0, 0, 4, 3), "bat.soc", VIEW_GRAPH15)
        assertEquals(setOf("bat.power"), trackedGraphKeys(saved, shrunk, isPhev = false))
        assertEquals(setOf("bat.power"), trackedGraphKeys(saved, number, isPhev = false))
        assertEquals(setOf("bat.power", "bat.soc"), trackedGraphKeys(saved, other, isPhev = false))
        // No session: only the saved layout; after «Готово» the new saved one narrows the set.
        assertEquals(setOf("bat.power"), trackedGraphKeys(saved, null, isPhev = false))
        assertEquals(emptySet<String>(), trackedGraphKeys(number, null, isPhev = false))
        // A single brick's PHEV-only metric is left out on an EV.
        val rpm = single(CellRect(0, 0, 4, 3), "phev.rpm", VIEW_GRAPH15)
        assertEquals(emptySet<String>(), trackedGraphKeys(rpm, null, isPhev = false))
        assertEquals(setOf("phev.rpm"), trackedGraphKeys(rpm, null, isPhev = true))
    }

    @Test fun groupViewsBySize() {
        val s = BrickSettings()
        assertEquals(VIEW_NUMBER, groupView(s, bat, "bat.soc", BrickSize.C1x1))
        assertEquals(VIEW_NUMBER, groupView(s, bat, "bat.power", BrickSize.C2x1))
        assertEquals(VIEW_GRAPH15, groupView(s, bat, "bat.power", BrickSize.C3x1))
        assertEquals(VIEW_NUMBER, groupView(s, bat, "bat.soc", BrickSize.C3x1))
        assertEquals(VIEW_GRAPH15, groupView(s, bat, "bat.power", BrickSize.C3x3))
        assertEquals(VIEW_RING, groupView(s, bat, "bat.soc", BrickSize.C4x4))
    }
    @Test fun singleViewsBySize() {
        val p = Metrics.byKey("bat.power")!!
        assertEquals(listOf(VIEW_NUMBER), singleViewsFor(p, BrickSize.C1x1))
        assertEquals(listOf(VIEW_NUMBER), singleViewsFor(p, BrickSize.C2x1))
        assertEquals(listOf(VIEW_NUMBER, VIEW_GRAPH5, VIEW_GRAPH15, VIEW_GRAPH60), singleViewsFor(p, BrickSize.C3x1))
        assertEquals(singleViews(p), singleViewsFor(p, BrickSize.C3x4))
    }
    @Test fun graphKeysBySize() {
        fun batAt(r: CellRect) = BrickLayout(pages = listOf(BrickPage("p", listOf(BrickInstance("b", "battery", STANDARD_DESIGN, r)))))
        assertEquals(emptySet<String>(), graphKeys(batAt(CellRect(0, 0, 1, 1)), false))
        assertEquals(emptySet<String>(), graphKeys(batAt(CellRect(0, 0, 2, 1)), false))
        assertEquals(setOf("bat.power"), graphKeys(batAt(CellRect(0, 0, 3, 1)), false))
        assertEquals(emptySet<String>(), graphKeys(batAt(CellRect(0, 0, 3, 2)), false))
        assertEquals(setOf("bat.power"), graphKeys(batAt(CellRect(0, 0, 3, 3)), false))
        assertEquals(setOf("bat.power"), graphKeys(batAt(CellRect(0, 0, 4, 4)), false))
    }
}
