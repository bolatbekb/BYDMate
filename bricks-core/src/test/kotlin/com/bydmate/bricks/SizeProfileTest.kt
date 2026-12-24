package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [profileOf] pinned to concrete expected values (NOT to the migrated functions, which now read the profile —
 * that would be a tautology). This is the durable guard that a future edit to [profileOf] cannot silently
 * change a tile's layout. Values are the ones the pre-refactor `when`s returned (verified against main).
 */
class SizeProfileTest {
    // shape keeps its own `when` (Layout.kt), so cross-checking against it is a real check.
    @Test fun shapeMatchesCurrent() =
        BrickSize.entries.forEach { assertEquals(it.name, it.shape, it.profile.shape) }

    @Test fun graphRoomSetPinned() = assertEquals(
        setOf(BrickSize.C3x1, BrickSize.C3x3, BrickSize.M, BrickSize.C3x4, BrickSize.C4x4, BrickSize.L, BrickSize.C12x6, BrickSize.C6x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C7x6, BrickSize.C8x6),
        BrickSize.entries.filter { it.profile.graphRoom }.toSet())

    @Test fun graphSlotSetPinned() = assertEquals(
        setOf(BrickSize.C3x1, BrickSize.C3x4, BrickSize.C4x4, BrickSize.L),
        BrickSize.entries.filter { it.profile.graphSlot }.toSet())

    @Test fun planNoGraphPinned() = BrickSize.entries.forEach {
        val e = when (it) {
            BrickSize.C1x1, BrickSize.C2x1, BrickSize.C1x2 -> SizePlan(1, 0, false)
            BrickSize.C3x1, BrickSize.C5x1 -> SizePlan(1, 1, false)
            BrickSize.S -> SizePlan(2, 1, false)
            BrickSize.C4x2 -> SizePlan(3, 1, false)
            BrickSize.C3x3 -> SizePlan(1, 3, false)
            BrickSize.M -> SizePlan(2, 2, false)
            BrickSize.C3x4 -> SizePlan(1, 4, false)
            BrickSize.C4x4 -> SizePlan(2, 3, false)
            BrickSize.L, BrickSize.C12x6, BrickSize.C6x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C7x6, BrickSize.C8x6 -> SizePlan(3, 3, false)
        }
        assertEquals(it.name, e, it.profile.planNoGraph)
    }

    @Test fun planGraphPinned() = BrickSize.entries.forEach {
        val e = when (it) {
            BrickSize.C1x1, BrickSize.C2x1, BrickSize.C1x2 -> SizePlan(1, 0, false)
            BrickSize.C3x1, BrickSize.C5x1 -> SizePlan(1, 0, true)
            BrickSize.S -> SizePlan(2, 1, false)
            BrickSize.C4x2 -> SizePlan(3, 1, false)
            BrickSize.C3x3 -> SizePlan(1, 3, false)
            BrickSize.M -> SizePlan(2, 2, false)
            BrickSize.C3x4 -> SizePlan(1, 3, true, graphLast = true)
            BrickSize.C4x4 -> SizePlan(2, 2, true, graphLast = true)
            BrickSize.L, BrickSize.C12x6, BrickSize.C6x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C7x6, BrickSize.C8x6 -> SizePlan(3, 2, true)
        }
        assertEquals(it.name, e, it.profile.planGraph)
    }

    @Test fun splitPinned() = BrickSize.entries.forEach {
        val noGraph = when (it) {
            BrickSize.C1x1, BrickSize.C2x1, BrickSize.C1x2, BrickSize.C3x1, BrickSize.C5x1 -> Triple(1f, 0f, 0f)
            BrickSize.S, BrickSize.C4x2 -> Triple(0.58f, 0f, 0.42f)
            BrickSize.C3x3 -> Triple(0.34f, 0f, 0.22f)
            BrickSize.M -> Triple(0.40f, 0f, 0.30f)
            BrickSize.C3x4 -> Triple(0.24f, 0f, 0.19f)
            BrickSize.C4x4, BrickSize.L, BrickSize.C12x6, BrickSize.C6x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C7x6, BrickSize.C8x6 -> Triple(0.28f, 0f, 0.24f)
        }
        val graph = when (it) {
            BrickSize.C3x4 -> Triple(0.26f, 0.20f, 0.18f)
            BrickSize.C4x4, BrickSize.L, BrickSize.C12x6, BrickSize.C6x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C7x6, BrickSize.C8x6 -> Triple(0.30f, 0.26f, 0.22f)
            else -> noGraph
        }
        assertEquals("noGraph ${it.name}", noGraph, it.profile.splitNoGraph)
        assertEquals("graph ${it.name}", graph, it.profile.splitGraph)
    }

    @Test fun singleViewScopePinned() {
        assertEquals(SingleViewScope.NUMBER_ONLY, BrickSize.C1x1.profile.singleViewScope)
        assertEquals(SingleViewScope.NUMBER_ONLY, BrickSize.C2x1.profile.singleViewScope)
        assertEquals(SingleViewScope.NUMBER_PLUS_GRAPHS, BrickSize.C3x1.profile.singleViewScope)
        assertEquals(SingleViewScope.NO_GRAPHS, BrickSize.S.profile.singleViewScope)
        assertEquals(SingleViewScope.NO_GRAPHS, BrickSize.C4x2.profile.singleViewScope)
        listOf(BrickSize.C5x1, BrickSize.C3x3, BrickSize.M, BrickSize.C3x4, BrickSize.C4x4, BrickSize.L, BrickSize.C12x6)
            .forEach { assertEquals(it.name, SingleViewScope.ALL, it.profile.singleViewScope) }
    }

    @Test fun inlineFlagsPinned() {
        assertEquals(setOf(BrickSize.C1x1, BrickSize.C2x1), BrickSize.entries.filter { it.profile.groupForceNumber }.toSet())
        assertEquals(setOf(BrickSize.C3x1), BrickSize.entries.filter { it.profile.groupNonGraphToNumber }.toSet())
        assertEquals(setOf(BrickSize.C4x4, BrickSize.L), BrickSize.entries.filter { it.profile.singleShowRange }.toSet())
        assertEquals(setOf(BrickSize.C3x1), BrickSize.entries.filter { it.profile.singleWideValue }.toSet())
        assertEquals(setOf(BrickSize.C3x1), BrickSize.entries.filter { it.profile.weatherRowCondition }.toSet())
        assertEquals(setOf(BrickSize.C3x1), BrickSize.entries.filter { it.profile.playerWide }.toSet())
    }
}
