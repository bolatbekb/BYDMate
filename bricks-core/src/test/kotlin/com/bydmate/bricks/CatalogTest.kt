package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    @Test fun keysUnique() = assertEquals(Metrics.ALL.size, Metrics.ALL.map { it.key }.toSet().size)

    @Test fun typeMetricsExist() = BrickTypes.ALL.forEach { t ->
        (t.metrics + t.defaults).forEach { assertNotNull(it, Metrics.byKey(it)) }
    }

    @Test fun defaultsAreSubsetOfMetrics() = BrickTypes.ALL.forEach { assertTrue(it.metrics.containsAll(it.defaults)) }

    @Test fun phevHiddenOnEv() {
        assertFalse(Metrics.available(Metrics.byKey("phev.fuel")!!, isPhev = false, leopard5 = false))
        assertTrue(Metrics.available(Metrics.byKey("phev.fuel")!!, isPhev = true, leopard5 = false))
    }

    @Test fun viewsFollowKind() {
        assertEquals(listOf("number", "graph5", "graph15", "graph60", "gauge", "bar", "ring"), singleViews(Metrics.byKey("bat.soc")!!))
        assertEquals(listOf("number", "bar"), singleViews(Metrics.byKey("bat.temp")!!))
        assertEquals(listOf("number"), singleViews(Metrics.byKey("climate.ac")!!))
        assertEquals(listOf("number", "graph5", "graph15", "graph60"), singleViews(Metrics.byKey("bat.voltage")!!))
        assertEquals(listOf("number", "graph5", "graph15", "graph60", "bar", "ring"), groupViews(Metrics.byKey("bat.soc")!!))
    }

    @Test fun templatesAreFullSmlTilings() {
        for (phev in listOf(false, true)) {
            val l = Templates.default(phev)
            assertEquals(2, l.pages.size)
            l.pages.forEach { p ->
                assertEquals(72, p.bricks.sumOf { it.rect.w * it.rect.h }) // every cell used
                p.bricks.forEach { b -> assertNotNull(sizeOf(b.rect)); assertTrue(Grid.inBounds(b.rect)); assertTrue(Grid.canPlace(p, b.rect, b.id)) }
            }
            val ids = l.pages.flatMap { p -> p.bricks.map { it.id } }
            assertEquals(ids.size, ids.toSet().size)
            assertEquals(l, LayoutJson.decode(LayoutJson.encode(l), BrickTypes.ALL.map { it.id }.toSet()) { setOf(STANDARD_DESIGN) })
        }
    }

    @Test fun evPageOneExact() = assertEquals(
        listOf("battery" to CellRect(0, 0, 4, 3), "climate" to CellRect(4, 0, 4, 3), "trip" to CellRect(8, 0, 4, 3),
            "player" to CellRect(0, 3, 4, 3), "single" to CellRect(4, 3, 4, 3), "buttons" to CellRect(8, 3, 4, 3)),
        Templates.default(false).pages[0].bricks.map { it.typeId to it.rect })

    @Test fun secondOfATypeGetsSuffix() = assertEquals("t-battery-2", Templates.default(true).pages[1].bricks.first().id)

    @Test fun evTemplateHasNoPhevAndNoWeather() {
        val ev = Templates.default(false).pages.flatMap { it.bricks }.map { it.typeId }
        assertFalse(ev.contains("phev")); assertFalse(ev.contains("weather"))
        val ph = Templates.default(true).pages.flatMap { it.bricks }.map { it.typeId }
        assertTrue(ph.contains("phev")); assertFalse(ph.contains("weather"))
    }

    @Test fun sizesPerType() {
        val all = BrickSize.entries
        listOf("battery", "climate", "trip", "phev", "single", "buttons", "clock", "weather").forEach { assertEquals(it, all, BrickTypes.byId(it)!!.sizes) }
        assertEquals(all - BrickSize.C1x1, BrickTypes.byId("player")!!.sizes)
    }
    @Test fun weatherIsInfo() = assertEquals(CatalogGroup.INFO, BrickTypes.byId("weather")!!.group)
    @Test fun templatesUseAllowedSizes() = listOf(true, false).forEach { phev ->
        Templates.default(phev).pages.flatMap { it.bricks }.forEach { b -> assertTrue(b.id, sizeOf(b.rect)!! in allowedSizes(b.typeId)) }
    }

    @Test fun typeTablePinned() {
        assertEquals(listOf("battery", "climate", "trip", "phev", "single", "player", "buttons", "clock", "weather"), BrickTypes.ALL.map { it.id })
        sizesPerType()
        assertEquals(listOf("phev"), BrickTypes.ALL.filter { it.phevOnly }.map { it.id })
        assertEquals("graph15", BrickTypes.byId("battery")!!.defaultViews["bat.power"])
        assertEquals(8, BrickTypes.byId("battery")!!.defaults.size)
    }

    @Test fun defaultViewsAreValidGroupViews() = BrickTypes.ALL.forEach { t ->
        t.defaultViews.forEach { (k, v) -> assertTrue("$k=$v", v in groupViews(Metrics.byKey(k)!!)) }
    }

    @Test fun catalogOrderAndPhev() {
        assertEquals(listOf("battery", "climate", "trip", "clock", "weather", "player", "buttons", "single"), Catalog.types(false).map { it.id })
        assertEquals(listOf("battery", "phev", "climate", "trip", "clock", "weather", "player", "buttons", "single"), Catalog.types(true).map { it.id })
    }

    @Test fun areaFitFirst() {
        val onlyL = BrickTypes.byId("trip")!!.copy(id = "bigOnly", sizes = listOf(BrickSize.L))
        val e = Catalog.forArea(listOf(onlyL, BrickTypes.byId("trip")!!), CellRect(0, 4, 6, 2))
        assertEquals(listOf("trip" to BrickSize.C4x2, "bigOnly" to null), e.map { it.type.id to it.size })
    }
    @Test fun roomSizesInGapAndPage() {
        val player = BrickTypes.byId("player")!!
        val bat = BrickTypes.byId("battery")!!
        val empty = BrickPage("p", emptyList())
        assertEquals(emptyList<BrickSize>(), Catalog.roomSizes(player, CellRect(11, 5, 1, 1), empty))
        assertEquals(listOf(BrickSize.C1x1), Catalog.roomSizes(bat, CellRect(11, 5, 1, 1), empty))
        assertEquals(BrickSize.entries, Catalog.roomSizes(bat, null, empty))
    }

    @Test fun roomSizesOnAFullishPageFollowFirstFree() {
        val bat = BrickTypes.byId("battery")!!
        // Everything but the last row is taken: only one-row sizes fit, in the type's order.
        val wall = BrickInstance("w", "battery", STANDARD_DESIGN, CellRect(0, 0, 12, 5), BrickSettings())
        val page = BrickPage("p", listOf(wall))
        assertEquals(listOf(BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1), Catalog.roomSizes(bat, null, page))
        assertEquals(listOf(BrickSize.C2x1, BrickSize.C3x1), Catalog.roomSizes(BrickTypes.byId("player")!!, null, page))
    }

    @Test fun playerSkipsOneByOneGap() {
        val e = Catalog.forArea(Catalog.types(false), CellRect(11, 5, 1, 1))
        assertEquals(null, e.first { it.type.id == "player" }.size)
        assertEquals(BrickSize.C1x1, e.first { it.type.id == "battery" }.size)
        assertTrue(e.takeWhile { it.size != null }.none { it.type.id == "player" })
    }
}
