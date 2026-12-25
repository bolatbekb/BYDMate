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
        assertFalse(Metrics.available(Metrics.byKey("phev.fuel")!!, isPhev = false, cellDiag = false))
        assertTrue(Metrics.available(Metrics.byKey("phev.fuel")!!, isPhev = true, cellDiag = false))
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
        val all = BrickSize.COMMON
        listOf("single", "clock", "weather").forEach { assertEquals(it, all, BrickTypes.byId(it)!!.sizes) }
        // a tile with enough to show across also takes the wide row (6×1)
        val wide = SizeRule.COMMON_WIDE.sizes
        BrickTypes.ALL.map { it.id }
            .filter { it !in setOf("single", "clock", "weather", "newYear", "player", "photos", "climateKeys", "cluster", "twoEnergies", "graphite", "navMap", "disus") }
            .forEach { assertEquals(it, wide, BrickTypes.byId(it)!!.sizes) }
        assertEquals(listOf(BrickSize.C1x1, BrickSize.C1x2, BrickSize.C4x2), BrickTypes.byId("disus")!!.sizes)
        assertEquals(listOf(BrickSize.C12x6), BrickTypes.byId("cluster")!!.sizes)
        assertEquals(listOf(BrickSize.C12x6), BrickTypes.byId("twoEnergies")!!.sizes)
        assertEquals(listOf(BrickSize.C12x6), BrickTypes.byId("graphite")!!.sizes)
        assertEquals(BrickSize.APP_TILE, BrickTypes.byId("navMap")!!.sizes)
        assertEquals(wide - BrickSize.C1x1, BrickTypes.byId("player")!!.sizes)
        assertEquals(listOf(BrickSize.S, BrickSize.C4x2, BrickSize.C3x3, BrickSize.M, BrickSize.C3x4, BrickSize.C4x4, BrickSize.L),
            BrickTypes.byId("photos")!!.sizes)
        assertEquals(listOf(BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1, BrickSize.C5x1, BrickSize.S, BrickSize.C4x2, BrickSize.C3x3,
            BrickSize.M, BrickSize.C4x4, BrickSize.L), BrickTypes.byId("climateKeys")!!.sizes)
    }
    @Test fun weatherIsInfo() = assertEquals(CatalogGroup.INFO, BrickTypes.byId("weather")!!.group)
    @Test fun templatesUseAllowedSizes() = listOf(true, false).forEach { phev ->
        Templates.default(phev).pages.flatMap { it.bricks }.forEach { b -> assertTrue(b.id, sizeOf(b.rect)!! in allowedSizes(b.typeId)) }
    }

    @Test fun typeTablePinned() {
        assertEquals(listOf("battery", "climate", "trip", "phev", "single", "player", "buttons", "clock", "weather", "newYear",
            "range", "charging", "drive", "speedo", "engine", "motors", "tyres", "body", "cabin", "health", "period", "navigator", "photos", "messages", "climateKeys", "cluster", "twoEnergies", "graphite", "navMap", "disus"),
            BrickTypes.ALL.map { it.id })
        sizesPerType()
        assertEquals(listOf("phev", "engine", "cluster"), BrickTypes.ALL.filter { it.phevOnly }.map { it.id })
        assertEquals("graph15", BrickTypes.byId("battery")!!.defaultViews["bat.power"])
        assertEquals(8, BrickTypes.byId("battery")!!.defaults.size)
        assertEquals(listOf("drive.speed", "drive.gear", "drive.mode", "drive.power", "drive.split", "drive.motorTempF",
            "drive.motorTempR", "drive.accel", "drive.brake"), BrickTypes.byId("drive")!!.defaults)
        assertEquals(mapOf("charge.power" to "graph15", "charge.soc" to "ring"), BrickTypes.byId("charging")!!.defaultViews)
    }

    @Test fun defaultViewsAreValidGroupViews() = BrickTypes.ALL.forEach { t ->
        t.defaultViews.forEach { (k, v) -> assertTrue("$k=$v", v in groupViews(Metrics.byKey(k)!!)) }
    }

    @Test fun catalogOrderAndPhev() {
        assertEquals(listOf("battery", "range", "charging", "twoEnergies", "climate", "drive", "speedo", "motors", "tyres", "body", "cabin",
            "health", "messages", "climateKeys", "disus", "trip", "period", "clock", "weather", "newYear", "navigator", "graphite", "navMap", "player", "photos", "buttons", "single"), Catalog.types(false).map { it.id })
        assertEquals(listOf("battery", "range", "charging", "twoEnergies", "phev", "engine", "cluster", "climate", "drive", "speedo", "motors", "tyres", "body",
            "cabin", "health", "messages", "climateKeys", "disus", "trip", "period", "clock", "weather", "newYear", "navigator", "graphite", "navMap", "player", "photos", "buttons", "single"), Catalog.types(true).map { it.id })
    }

    @Test fun `the range tile carries the forecast-vs-car pairs, the levels left and to full`() {
        val range = BrickTypes.byId("range")!!
        // owner 2026-12-20: total/EV/ICE each as car and BYDMate, then % / kWh-litres left, then to full
        assertEquals(
            listOf("range.total", "range.real", "range.car", "range.realEv", "range.fuel", "range.realFuel",
                "range.batPct", "range.fuelPct", "range.batKwh", "range.fuelL", "range.batToFull", "range.fuelToFull"),
            range.defaults,
        )
        assertFalse(range.fixedParts)
        // the original PHEV tile stays configurable
        assertTrue(BrickTypes.byId("phev")!!.metrics.contains("phev.fuel"))
    }

    @Test fun customBricks() =
        assertEquals(listOf("cluster", "twoEnergies", "graphite", "navMap"), BrickTypes.ALL.filter { it.custom }.map { it.id })

    // The bricks that take the whole page have a tab of their own, «На всю страницу» (owner 2026-12-10).
    @Test fun eachTypeHasItsTab() {
        fun tab(t: CatalogTab) = BrickTypes.ALL.filter { it.catalogTab == t }.map { it.id }
        assertEquals(listOf("cluster", "twoEnergies", "graphite"), tab(CatalogTab.FULL_PAGE))
        assertEquals(listOf("navMap"), tab(CatalogTab.CUSTOM))
        assertEquals(BrickTypes.ALL.filter { !it.custom }.map { it.id }, tab(CatalogTab.STANDARD))
    }

    @Test fun aWholePageTypeGoesToItsTabByItsSize() {
        val plain = BrickTypes.ALL.first { !it.custom }
        assertEquals(CatalogTab.FULL_PAGE, plain.copy(sizes = listOf(BrickSize.C12x6), custom = true).catalogTab)
        assertEquals(CatalogTab.CUSTOM, plain.copy(sizes = listOf(BrickSize.C6x6), custom = true).catalogTab)
    }

    @Test fun evOnlyAndCellDiag() {
        val cost = Metrics.byKey("trip.cost")!!
        assertTrue(Metrics.available(cost, isPhev = false, cellDiag = false))
        assertFalse(Metrics.available(cost, isPhev = true, cellDiag = false))
        val diag = Metrics.byKey("bat.diagSpread")!!
        assertFalse(Metrics.available(diag, isPhev = false, cellDiag = false))
        assertTrue(Metrics.available(diag, isPhev = true, cellDiag = true))
    }

    @Test fun collectedPinned() = assertEquals(
        mapOf("bat.diagSpread" to Collect.CELLS, "bat.diagProbes" to Collect.CELLS, "health.errors" to Collect.DTC_SCAN),
        Metrics.ALL.filter { it.collect != null }.associate { it.key to it.collect })

    @Test fun multiViewsNumberOnly() = assertEquals(listOf("number"), singleViews(Metrics.byKey("tyre.pressure")!!))

    @Test fun tripDefaultsByCar() {
        val trip = BrickTypes.byId("trip")!!
        assertEquals(listOf("trip.km", "trip.consumption", "trip.cost", "trip.kwh", "trip.duration", "trip.avgSpeed"),
            enabledKeys(BrickSettings(), trip, isPhev = false))
        // a PHEV's trip shows its litres per 100 right after the kWh per 100
        assertEquals(listOf("trip.km", "trip.consumption", "trip.fuel", "trip.kwh", "trip.duration", "trip.avgSpeed"),
            enabledKeys(BrickSettings(), trip, isPhev = true))
        // on an EV only the all-car metrics stay (the PHEV-only total/EV/ICE/fuel rows drop out)
        assertEquals(listOf("range.real", "range.car", "range.batPct", "range.batKwh", "range.batToFull"),
            enabledKeys(BrickSettings(), BrickTypes.byId("range")!!, isPhev = false))
    }

    @Test fun periodDefaultsByCar() {
        val period = BrickTypes.byId("period")!!
        assertEquals(listOf("period.todayKm", "period.cost", "period.km", "period.kwh100"),
            enabledKeys(BrickSettings(), period, isPhev = false))
        // the panel shows at most 4 cells: a PHEV's litres per 100 come 4th, its kWh per 100 is the 5th
        assertEquals(listOf("period.todayKm", "period.cost", "period.km", "period.fuel", "period.kwh100"),
            enabledKeys(BrickSettings(), period, isPhev = true))
        assertEquals(4, periodShow(BrickSize.L)!!.cells)
    }

    @Test fun litresPer100OfTripAndPeriodArePhevOnly() =
        assertEquals(listOf(Availability.PHEV, Availability.PHEV),
            listOf("trip.fuel", "period.fuel").map { Metrics.byKey(it)!!.availability })

    @Test fun carGroupHoldsCarBricks() = assertEquals(listOf("drive", "speedo", "motors", "tyres", "body", "cabin", "health", "messages", "climateKeys", "disus"),
        BrickTypes.ALL.filter { it.group == CatalogGroup.CAR }.map { it.id })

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
        assertEquals(SizeRule.COMMON_WIDE.sizes, Catalog.roomSizes(bat, null, empty))
    }

    @Test fun roomSizesOnAFullishPageFollowFirstFree() {
        val bat = BrickTypes.byId("battery")!!
        // Everything but the last row is taken: only one-row sizes fit, in the type's order.
        val wall = BrickInstance("w", "battery", STANDARD_DESIGN, CellRect(0, 0, 12, 5), BrickSettings())
        val page = BrickPage("p", listOf(wall))
        assertEquals(listOf(BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1, BrickSize.C5x1, BrickSize.C6x1), Catalog.roomSizes(bat, null, page))
        assertEquals(listOf(BrickSize.C2x1, BrickSize.C3x1, BrickSize.C5x1, BrickSize.C6x1), Catalog.roomSizes(BrickTypes.byId("player")!!, null, page))
    }

    @Test fun playerSkipsOneByOneGap() {
        val e = Catalog.forArea(Catalog.types(false), CellRect(11, 5, 1, 1))
        assertEquals(null, e.first { it.type.id == "player" }.size)
        assertEquals(BrickSize.C1x1, e.first { it.type.id == "battery" }.size)
        assertTrue(e.takeWhile { it.size != null }.none { it.type.id == "player" })
    }
}
