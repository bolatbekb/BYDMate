package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SizedLayoutTest {
    private val six = listOf("a", "b", "c", "d", "e", "f")
    private val none: (String) -> String = { VIEW_NUMBER }
    private val cGraph: (String) -> String = { if (it == "c") VIEW_GRAPH15 else VIEW_NUMBER }
    @Test fun small() = assertEquals(SizedLayout("a", null, null, listOf("b", "c"), 2, 1, 3), sizedLayout(six, null, BrickSize.S, cGraph))
    @Test fun medium() = assertEquals(SizedLayout("a", null, null, listOf("b", "c", "d", "e"), 2, 2, 1), sizedLayout(six, null, BrickSize.M, cGraph))
    @Test fun largeWithGraph() = assertEquals(SizedLayout("a", null, "c", listOf("b", "d", "e", "f"), 3, 2, 0), sizedLayout(six, null, BrickSize.L, cGraph))
    @Test fun largeNoGraph() = assertEquals(SizedLayout("a", null, null, listOf("b", "c", "d", "e", "f"), 3, 3, 0), sizedLayout(six, null, BrickSize.L, none))
    @Test fun narrowCapsColumns() = assertEquals(SizedLayout("a", null, null, listOf("b", "c"), 1, 2, 3), sizedLayout(six, null, BrickSize.M, none, maxColumns = 1))
    @Test fun heroIsNeverTheGraph() = assertNull(sizedLayout(six, "c", BrickSize.L, cGraph).graph)
    private val eight = listOf("h", "p", "t", "r", "s", "c", "v", "i")
    private val pGraph: (String) -> String = { if (it == "p") VIEW_GRAPH15 else VIEW_NUMBER }
    @Test fun tiny() = assertEquals(SizedLayout("h", null, null, emptyList(), 1, 0, 7), sizedLayout(eight, null, BrickSize.C1x1, pGraph))
    @Test fun twoByOne() = assertEquals(SizedLayout("h", null, null, emptyList(), 1, 0, 7), sizedLayout(eight, null, BrickSize.C2x1, pGraph))
    @Test fun threeByOneGraph() = assertEquals(SizedLayout("h", null, "p", emptyList(), 1, 0, 6), sizedLayout(eight, null, BrickSize.C3x1, pGraph))
    @Test fun threeByOneSecondValue() = assertEquals(SizedLayout("h", null, null, listOf("p"), 1, 1, 6), sizedLayout(eight, null, BrickSize.C3x1, none))
    @Test fun threeByThreeColumn() = assertEquals(SizedLayout("h", null, null, listOf("p", "t", "r"), 1, 3, 4), sizedLayout(eight, null, BrickSize.C3x3, pGraph))
    @Test fun threeByFourGraphLast() = assertEquals(
        SizedLayout("h", null, "p", listOf("t", "r", "s"), 1, 3, 3, graphLast = true), sizedLayout(eight, null, BrickSize.C3x4, pGraph))
    @Test fun threeByFourNoGraph() = assertEquals(SizedLayout("h", null, null, listOf("p", "t", "r", "s"), 1, 4, 3), sizedLayout(eight, null, BrickSize.C3x4, none))
    @Test fun fourByFourGraphLast() = assertEquals(
        SizedLayout("h", null, "p", listOf("t", "r", "s", "c"), 2, 2, 2, graphLast = true), sizedLayout(eight, null, BrickSize.C4x4, pGraph))
    @Test fun fourByFourNoGraph() = assertEquals(SizedLayout("h", null, null, listOf("p", "t", "r", "s", "c", "v"), 2, 3, 1), sizedLayout(eight, null, BrickSize.C4x4, none))
    @Test fun empty() = assertEquals(SizedLayout(null, null, null, emptyList(), 2, 1, 0), sizedLayout(emptyList(), null, BrickSize.S, none))
}
