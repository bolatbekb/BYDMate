package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SizedLayoutTest {
    private val six = listOf("a", "b", "c", "d", "e", "f")
    private val none: (String) -> String = { VIEW_NUMBER }
    private val cGraph: (String) -> String = { if (it == "c") VIEW_GRAPH15 else VIEW_NUMBER }
    @Test fun small() = assertEquals(SizedLayout("a", null, listOf("b", "c"), 2, 1, 3), sizedLayout(six, null, BrickSize.S, cGraph))
    @Test fun medium() = assertEquals(SizedLayout("a", null, listOf("b", "c", "d", "e"), 2, 2, 1), sizedLayout(six, null, BrickSize.M, cGraph))
    @Test fun largeWithGraph() = assertEquals(SizedLayout("a", "c", listOf("b", "d", "e", "f"), 3, 2, 0), sizedLayout(six, null, BrickSize.L, cGraph))
    @Test fun largeNoGraph() = assertEquals(SizedLayout("a", null, listOf("b", "c", "d", "e", "f"), 3, 3, 0), sizedLayout(six, null, BrickSize.L, none))
    @Test fun narrowCapsColumns() = assertEquals(SizedLayout("a", null, listOf("b", "c"), 1, 2, 3), sizedLayout(six, null, BrickSize.M, none, maxColumns = 1))
    @Test fun heroIsNeverTheGraph() = assertNull(sizedLayout(six, "c", BrickSize.L, cGraph).graph)
    @Test fun empty() = assertEquals(SizedLayout(null, null, emptyList(), 2, 1, 0), sizedLayout(emptyList(), null, BrickSize.S, none))
}
