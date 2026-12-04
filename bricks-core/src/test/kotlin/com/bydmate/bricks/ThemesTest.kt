package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThemesTest {
    private fun multi(vararg v: Double?) = MetricValue.Multi(v.toList())

    @Test fun multiSummaries() {
        assertEquals(MultiSummary.Range(220.0, 250.0), multiSummary("tyre.pressure", multi(220.0, 250.0, 240.0, null)))
        assertNull(multiSummary("tyre.temp", multi(null, null, null, null)))
        assertEquals(MultiSummary.Count(2), multiSummary("body.doors", multi(1.0, 0.0, 1.0, null)))
        assertEquals(MultiSummary.Count(0), multiSummary("body.doors", multi(0.0, 0.0, 0.0, 0.0)))
        assertEquals(MultiSummary.Count(1), multiSummary("body.windows", multi(0.0, 12.0, 0.0, 0.0)))
        assertEquals(MultiSummary.Count(1), multiSummary("cabin.belts", multi(1.0, 0.0, null, 1.0, null)))
        assertEquals(MultiSummary.Count(2), multiSummary("cabin.seats", multi(1.0, 1.0, 0.0, null, 0.0)))
        assertNull(multiSummary("bat.soc", multi(1.0)))
    }

    @Test fun invalidBinaryReadingsAreUnknownNotFine() {
        // 2 = invalid belt / door reading: never «all buckled» / «all closed»
        assertNull(multiSummary("cabin.belts", multi(2.0, null, null, null, null)))
        assertNull(multiSummary("body.doors", multi(2.0, 2.0, null, null)))
        assertEquals(MultiSummary.Count(1), multiSummary("body.doors", multi(2.0, 1.0, 0.0, null)))
        assertEquals(listOf(null, null, null, null, null), beltSeats(listOf(2, 2, 0, 0, 0), listOf(2, 2, 1, 1, 1)))
        assertNull(bodyOpen(mapOf("body.doors" to multi(2.0, 2.0, 2.0, 2.0))))
        assertEquals(SeatState.UNKNOWN, seatState(null, 1.0, beltsShown = true))
        assertEquals(SeatState.UNKNOWN, seatState(2.0, null))
        assertEquals(SeatState.EMPTY, seatState(null, 0.0, beltsShown = true))
    }

    @Test fun beltsCountOnlyOccupiedSeats() =
        assertEquals(listOf(1.0, 0.0, null, 1.0, null), beltSeats(listOf(1, 0, 0, 1, null), listOf(2, 2, 1, 2, 2)))

    @Test fun seatStates() {
        assertEquals(SeatState.BUCKLED, seatState(1.0, 1.0)); assertEquals(SeatState.UNBUCKLED, seatState(0.0, 1.0))
        assertEquals(SeatState.OCCUPIED, seatState(null, 1.0)); assertEquals(SeatState.EMPTY, seatState(null, 0.0))
        assertEquals(SeatState.UNKNOWN, seatState(null, null))
    }

    @Test fun bodyOpenCounts() {
        assertEquals(3, bodyOpen(mapOf("body.doors" to multi(1.0, 0.0, 0.0, 1.0), "body.trunk" to MetricValue.Flag(true), "body.hood" to MetricValue.Flag(false))))
        assertEquals(0, bodyOpen(mapOf("body.frunk" to MetricValue.Flag(false))))
        assertNull(bodyOpen(emptyMap()))
    }

    @Test fun healthProblemsNullWhenUnknown() {
        assertEquals(4, healthProblems(mapOf("health.errors" to MetricValue.Num(2.0), "health.alerts" to MetricValue.Num(1.0), "health.keyBattery" to MetricValue.Flag(true))))
        assertNull(healthProblems(mapOf("health.keyBattery" to MetricValue.Flag(false))))
        assertEquals(0, healthProblems(mapOf("health.errors" to MetricValue.Num(0.0), "health.keyBattery" to MetricValue.Flag(false))))
        assertEquals(1, healthProblems(mapOf("health.keyBattery" to MetricValue.Flag(true))))
        assertNull(healthProblems(mapOf("health.v12" to MetricValue.Num(12.5))))
    }

    @Test fun tripCostRules() {
        assertEquals(2.0, tripCost(10.0, 0.2, false)!!, 1e-9); assertEquals(0.0, tripCost(-1.5, 0.2, false)!!, 1e-9)
        assertNull(tripCost(10.0, 0.0, false)); assertNull(tripCost(10.0, null, false))
        assertNull(tripCost(null, 0.2, false)); assertNull(tripCost(10.0, 0.2, true))
    }

    @Test fun schemaBySize() {
        val g = SchemaShow(SchemaPart.GROUP, false)
        assertEquals(listOf(g, g, g, g, SchemaShow(SchemaPart.SCHEMA, false), SchemaShow(SchemaPart.SCHEMA, false)) +
            List(5) { SchemaShow(SchemaPart.SCHEMA, true) }, BrickSize.entries.map { schemaShow("tyres", it) })
        assertEquals(listOf(g, g, g, g, SchemaShow(SchemaPart.SUMMARY, false), SchemaShow(SchemaPart.SUMMARY, false),
            SchemaShow(SchemaPart.SCHEMA, false), SchemaShow(SchemaPart.SCHEMA, false), SchemaShow(SchemaPart.SCHEMA, false),
            SchemaShow(SchemaPart.SCHEMA, true), SchemaShow(SchemaPart.SCHEMA, true)), BrickSize.entries.map { schemaShow("body", it) })
        assertEquals(BrickSize.entries.map { schemaShow("body", it) }, BrickSize.entries.map { schemaShow("cabin", it) })
    }

    @Test fun panelsBySize() {
        assertEquals(listOf(null, null, null, null, PanelShow(3, false, 0), PanelShow(4, false, 0), PanelShow(2, true, 0),
            PanelShow(3, true, 0), PanelShow(2, true, 3), PanelShow(3, true, 3), PanelShow(4, true, 5)), BrickSize.entries.map(::periodShow))
        assertEquals(listOf(null, null, null, null, PanelShow(2, false, 0), PanelShow(3, false, 0), PanelShow(3, false, 0),
            PanelShow(4, false, 0), PanelShow(3, false, 3), PanelShow(4, false, 3), PanelShow(4, false, 5)), BrickSize.entries.map(::healthShow))
    }
}
