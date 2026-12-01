package com.bydmate.bricks

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

private val S = BrickSize.S
private val M = BrickSize.M
private val L = BrickSize.L
private fun b(id: String, c: Int, r: Int, s: BrickSize, t: String = "battery") = BrickInstance(id, t, STANDARD_DESIGN, CellRect(c, r, s.w, s.h))
private fun lay(vararg bs: BrickInstance) = BrickLayout(pages = listOf(BrickPage("p1", bs.toList())))
private fun BrickLayout.rect(id: String) = pages.flatMap { it.bricks }.first { it.id == id }.rect

class EditOpsTest {
    @Test fun moveToFreePlace() = assertEquals(CellRect(6, 0, 3, 2), EditOps.move(lay(b("a", 0, 0, S)), 0, "a", 6, 0)!!.rect("a"))
    @Test fun moveOntoOccupiedIsNull() = assertNull(EditOps.move(lay(b("a", 0, 0, S), b("b", 3, 0, S)), 0, "a", 2, 0))
    @Test fun moveOutOfGridIsNull() = assertNull(EditOps.move(lay(b("a", 0, 0, S)), 0, "a", 10, 0))
    @Test fun growKeepsTopLeftWhenFree() = assertEquals(CellRect(0, 0, 4, 3), EditOps.resize(lay(b("a", 0, 0, S)), 0, "a", M)!!.rect("a"))
    @Test fun growNearEdgeShifts() = assertEquals(CellRect(6, 2, 6, 4), EditOps.resize(lay(b("a", 8, 3, M)), 0, "a", L)!!.rect("a"))
    @Test fun growBlockedIsNull() {
        val l = lay(b("a", 0, 0, S), b("b", 3, 0, S))
        assertNull(EditOps.resize(l, 0, "a", M)); assertEquals(setOf(S), EditOps.availableSizes(l, 0, "a"))
    }
    @Test fun shrinkKeepsTopLeft() = assertEquals(CellRect(6, 2, 3, 2), EditOps.resize(lay(b("a", 6, 2, L)), 0, "a", S)!!.rect("a"))
    @Test fun addGoesToFirstFree() {
        val (l, id) = EditOps.add(lay(b("a", 0, 0, M)), 0, "climate", M)!!
        assertEquals("b-climate-1", id); assertEquals(CellRect(4, 0, 4, 3), l.rect(id))
    }
    @Test fun addIntoArea() = EditOps.add(lay(b("a", 0, 0, L)), 0, "trip", S, area = CellRect(0, 4, 6, 2))!!.let { (l, id) -> assertEquals(CellRect(0, 4, 3, 2), l.rect(id)) }
    @Test fun addTooBigForAreaIsNull() = assertNull(EditOps.add(lay(b("a", 0, 0, L)), 0, "trip", M, area = CellRect(0, 4, 6, 2)))
    @Test fun addNoRoomIsNull() = assertNull(EditOps.add(Templates.default(false), 0, "trip", S))
    @Test fun newIdsUniqueAcrossPages() {
        val l = BrickLayout(pages = listOf(BrickPage("p1", emptyList()), BrickPage("p2", listOf(b("b-trip-1", 0, 0, S, "trip")))))
        assertEquals("b-trip-2", EditOps.add(l, 0, "trip", S)!!.second)
    }
    @Test fun arrangeCompactsUpLeft() {
        val l = EditOps.arrange(lay(b("m", 8, 3, M), b("s", 0, 4, S)), 0)
        assertEquals(CellRect(0, 0, 4, 3), l.rect("m")); assertEquals(CellRect(4, 0, 3, 2), l.rect("s"))
    }
    @Test fun arrangeKeepsFullTemplatePages() = Templates.default(true).let { t -> assertEquals(t, EditOps.arrange(EditOps.arrange(t, 0), 1)) }
}
