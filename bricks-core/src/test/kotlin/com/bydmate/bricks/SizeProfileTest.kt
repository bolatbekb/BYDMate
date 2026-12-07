package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [profileOf] reproduces exactly what the current size-keyed functions return (behaviour-preserving). When a
 * function is migrated to read the profile (T2+), these pin that the profile already carried the same value.
 */
class SizeProfileTest {
    @Test fun shapeMatchesCurrent() =
        BrickSize.entries.forEach { assertEquals(it.name, it.shape, it.profile.shape) }

    @Test fun graphRoomMatchesCurrent() =
        BrickSize.entries.forEach { assertEquals(it.name, graphRoom(it), it.profile.graphRoom) }

    @Test fun planMatchesCurrentForBothFlags() = BrickSize.entries.forEach {
        assertEquals("noGraph ${it.name}", sizePlan(it, false), it.profile.planNoGraph)
        assertEquals("graph ${it.name}", sizePlan(it, true), it.profile.planGraph)
    }

    /** GRAPH_SIZES is private; pin the dedicated-graph-slot set the profile must reproduce. */
    @Test fun graphSlotIsTheGraphSizes() {
        val slot = BrickSize.entries.filter { it.profile.graphSlot }.toSet()
        assertEquals(setOf(BrickSize.C3x1, BrickSize.C3x4, BrickSize.C4x4, BrickSize.L), slot)
    }

    /** The size-half of singleViewsFor, pinned (verified end-to-end by Metrics/Catalog tests after T2). */
    @Test fun singleViewScopePinned() {
        assertEquals(SingleViewScope.NUMBER_ONLY, BrickSize.C1x1.profile.singleViewScope)
        assertEquals(SingleViewScope.NUMBER_ONLY, BrickSize.C2x1.profile.singleViewScope)
        assertEquals(SingleViewScope.NUMBER_PLUS_GRAPHS, BrickSize.C3x1.profile.singleViewScope)
        assertEquals(SingleViewScope.NO_GRAPHS, BrickSize.S.profile.singleViewScope)
        assertEquals(SingleViewScope.NO_GRAPHS, BrickSize.C4x2.profile.singleViewScope)
        listOf(BrickSize.C5x1, BrickSize.C3x3, BrickSize.M, BrickSize.C3x4, BrickSize.C4x4, BrickSize.L, BrickSize.C12x6)
            .forEach { assertEquals(it.name, SingleViewScope.ALL, it.profile.singleViewScope) }
    }

    /** The folded inline booleans (today `size == …`), pinned so T5 can wire the sites to them. */
    @Test fun inlineFlagsPinned() {
        assertEquals(setOf(BrickSize.C1x1, BrickSize.C2x1), BrickSize.entries.filter { it.profile.groupForceNumber }.toSet())
        assertEquals(setOf(BrickSize.C3x1), BrickSize.entries.filter { it.profile.groupNonGraphToNumber }.toSet())
        assertEquals(setOf(BrickSize.C4x4, BrickSize.L), BrickSize.entries.filter { it.profile.singleShowRange }.toSet())
        assertEquals(setOf(BrickSize.C3x1), BrickSize.entries.filter { it.profile.singleWideValue }.toSet())
        assertEquals(setOf(BrickSize.C3x1), BrickSize.entries.filter { it.profile.weatherRowCondition }.toSet())
        assertEquals(setOf(BrickSize.C3x1), BrickSize.entries.filter { it.profile.playerWide }.toSet())
    }
}
