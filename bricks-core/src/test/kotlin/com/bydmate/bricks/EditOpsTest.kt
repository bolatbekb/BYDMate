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
    @Test fun anchoredGrowLeftUp() = assertEquals(
        CellRect(5, 1, 6, 4),
        EditOps.resizeAnchored(lay(b("a", 7, 2, M)), 0, "a", L, Corner.BOTTOM_RIGHT)!!.rect("a"),
    )
    @Test fun anchoredShrinkKeepsAnchor() {
        val l = lay(b("a", 2, 1, L))
        assertEquals(CellRect(2, 1, 3, 2), EditOps.resizeAnchored(l, 0, "a", S, Corner.TOP_LEFT)!!.rect("a"))
        assertEquals(CellRect(5, 1, 3, 2), EditOps.resizeAnchored(l, 0, "a", S, Corner.TOP_RIGHT)!!.rect("a"))
        assertEquals(CellRect(2, 3, 3, 2), EditOps.resizeAnchored(l, 0, "a", S, Corner.BOTTOM_LEFT)!!.rect("a"))
    }
    @Test fun anchoredSameSizeIsUnchanged() = lay(b("a", 0, 0, S)).let { l -> assertEquals(l, EditOps.resizeAnchored(l, 0, "a", S, Corner.TOP_LEFT)) }
    @Test fun anchoredBlockedIsNull() = assertNull(EditOps.resizeAnchored(lay(b("a", 0, 0, S), b("b", 3, 0, S)), 0, "a", M, Corner.TOP_LEFT))
    @Test fun anchoredOutOfBoundsIsNull() {
        assertNull(EditOps.resizeAnchored(lay(b("a", 9, 4, S)), 0, "a", M, Corner.TOP_LEFT))
        assertNull(EditOps.resizeAnchored(lay(b("a", 0, 0, S)), 0, "a", M, Corner.BOTTOM_RIGHT))
        assertNull(EditOps.resizeAnchored(lay(b("a", 0, 0, S)), 0, "x", M, Corner.TOP_LEFT))
    }
    @Test fun snapPicksNearestFitting() {
        val free = lay(b("a", 0, 0, S))
        assertEquals(AnchoredSnap(BrickSize.C4x4, false), EditOps.snapAnchored(free, 0, "a", Corner.TOP_LEFT, 4, 4))
        assertEquals(AnchoredSnap(L, false), EditOps.snapAnchored(free, 0, "a", Corner.TOP_LEFT, 9, 5))
        assertEquals(AnchoredSnap(BrickSize.C1x1, false), EditOps.snapAnchored(free, 0, "a", Corner.TOP_LEFT, 1, 1))
        // L is wanted but a neighbour at col 5 blocks it; 4x4 still fits, so it is shown and the want is blocked.
        val tight = lay(b("a", 0, 0, S), b("b", 5, 0, S))
        assertEquals(AnchoredSnap(BrickSize.C4x4, true), EditOps.snapAnchored(tight, 0, "a", Corner.TOP_LEFT, 6, 4))
    }
    @Test fun snapRespectsTypeSizes() = assertEquals(AnchoredSnap(BrickSize.C2x1, false),
        EditOps.snapAnchored(lay(b("p", 0, 0, S, "player")), 0, "p", Corner.TOP_LEFT, 1, 1))
    @Test fun playerWantingOneByOneIsNotBlocked() {
        val l = lay(b("p", 9, 4, S, "player"))
        val snap = EditOps.snapAnchored(l, 0, "p", Corner.BOTTOM_RIGHT, 1, 1)
        assertEquals(AnchoredSnap(BrickSize.C2x1, false), snap)
        assertEquals(CellRect(10, 5, 2, 1), EditOps.resizeAnchored(l, 0, "p", snap.size, Corner.BOTTOM_RIGHT)!!.rect("p"))
    }
    @Test fun addRefusesDisallowedSize() = assertNull(EditOps.add(lay(), 0, "player", BrickSize.C1x1))
    @Test fun cornerOpposite() = assertEquals(
        listOf(Corner.BOTTOM_RIGHT, Corner.BOTTOM_LEFT, Corner.TOP_RIGHT, Corner.TOP_LEFT),
        Corner.entries.map { it.opposite },
    )
    @Test fun snapKeepsCurrentWhenNothingFits() {
        val l = lay(b("a", 0, 0, S), b("b", 3, 0, S), b("c", 0, 2, S))
        assertEquals(AnchoredSnap(S, true), EditOps.snapAnchored(l, 0, "a", Corner.TOP_LEFT, 6, 4))
        assertEquals(AnchoredSnap(S, false), EditOps.snapAnchored(l, 0, "a", Corner.TOP_LEFT, 3, 2))
    }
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
