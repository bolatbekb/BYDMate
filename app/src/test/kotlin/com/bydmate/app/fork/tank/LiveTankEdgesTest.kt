package com.bydmate.app.fork.tank

import com.bydmate.app.fork.trips.TripEvent
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * fork (2026-12-11): the tank % at a trip's edges comes from the fork's own trip tracker, which runs whatever feeds the
 * author's trips (on a car whose trips come from its EnergyData the author's recorder is passive and wrote none).
 */
class LiveTankEdgesTest {
    private fun ev(name: String, start: Long?) = TripEvent(name, listOfNotNull(start?.let { "start" to it }))

    @Test fun anOpenWritesTheStartEdge() {
        assertEquals(listOf(TankEdgeWrite(100L, TankEdge.START)), LiveTankEdges.writes(listOf(ev("open", 100L))) { true })
    }

    @Test fun aFinishWithAFreshEndReadingWritesTheEndEdge() {
        assertEquals(listOf(TankEdgeWrite(100L, TankEdge.END)), LiveTankEdges.writes(listOf(ev("finish", 100L))) { true })
    }

    @Test fun aStaleEndReadingWritesNothing() {
        assertEquals(emptyList<TankEdgeWrite>(), LiveTankEdges.writes(listOf(ev("finish", 100L))) { false })
    }

    @Test fun otherEventsAndAMissingStartWriteNothing() {
        val events = listOf(ev("restore", 100L), ev("drive", 100L), ev("open", null), ev("finish", null))
        assertEquals(emptyList<TankEdgeWrite>(), LiveTankEdges.writes(events) { true })
    }
}
