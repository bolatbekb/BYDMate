package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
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
        assertEquals(listOf("number", "gauge", "bar", "ring"), groupViews(Metrics.byKey("bat.soc")!!))
    }

    @Ignore("templates on S/M/L in Task 3")
    @Test fun templatesFitTheGridAndRoundTrip() {
        for (phev in listOf(false, true)) {
            val l = Templates.default(phev)
            l.pages.forEach { p -> p.bricks.forEach { b ->
                assertTrue(Grid.inBounds(b.rect)); assertTrue(Grid.canPlace(p, b.rect, ignoreId = b.id))
                assertNotNull(sizeOf(b.rect))
            } }
            assertEquals(l, LayoutJson.decode(LayoutJson.encode(l), BrickTypes.ALL.map { it.id }.toSet()) { setOf("standard") })
        }
    }

    @Test fun evTemplateHasNoPhevAndNoWeather() {
        val ev = Templates.default(false).pages.flatMap { it.bricks }.map { it.typeId }
        assertFalse(ev.contains("phev")); assertFalse(ev.contains("weather"))
        val ph = Templates.default(true).pages.flatMap { it.bricks }.map { it.typeId }
        assertTrue(ph.contains("phev")); assertFalse(ph.contains("weather"))
    }

    @Test fun typeTablePinned() {
        assertEquals(listOf("battery", "climate", "trip", "phev", "single", "player", "buttons"), BrickTypes.ALL.map { it.id })
        BrickTypes.ALL.forEach { assertEquals(BrickSize.entries, it.sizes) }
        assertEquals(listOf("phev"), BrickTypes.ALL.filter { it.phevOnly }.map { it.id })
        assertEquals("graph15", BrickTypes.byId("battery")!!.defaultViews["bat.power"])
        assertEquals(8, BrickTypes.byId("battery")!!.defaults.size)
    }

    @Test fun defaultViewsAreValidGroupViews() = BrickTypes.ALL.forEach { t ->
        t.defaultViews.forEach { (k, v) -> assertTrue("$k=$v", v in singleViews(Metrics.byKey(k)!!)) }
    }
}
