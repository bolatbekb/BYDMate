package com.bydmate.bricks

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue

private fun b(id: String, c: Int, r: Int, s: BrickSize) = BrickInstance(id, "battery", STANDARD_DESIGN, CellRect(c, r, s.w, s.h))
private fun lay(vararg bs: BrickInstance) = BrickLayout(pages = listOf(BrickPage("p1", bs.toList())))
private val S = BrickSize.S

class EditSessionTest {
    @Test fun cancelGivesOriginal() {
        val o = lay(b("a", 6, 4, S))
        val s = EditSession(o, o).arrange().apply(EditOps.resizeAnchored(o, 0, "a", BrickSize.M, Corner.BOTTOM_RIGHT))
        assertEquals(o, s.original); assertTrue(EditSession(o, o).arrange().changed)
    }
    @Test fun undoArrangeOneStep() {
        val o = lay(b("a", 6, 4, S)); val s1 = EditSession(o, o).arrange()
        assertTrue(s1.canUndoArrange); assertEquals(o, s1.undoArrange().current); assertFalse(s1.undoArrange().canUndoArrange)
    }
    @Test fun anyEditDropsUndo() { val o = lay(b("a", 6, 4, S)); assertFalse(EditSession(o, o).arrange().apply(EditOps.remove(o, 0, "a")).canUndoArrange) }
    @Test fun failedEditKeepsState() { val s = EditSession(lay(), lay()); assertSame(s, s.apply(null)) }
    @Test fun finishWritesOnlyWhenChanged() {
        val o = lay(b("a", 0, 0, S)); assertNull(EditSession(o, o).finish())
        val moved = EditOps.move(o, 0, "a", 3, 0)!!; assertEquals(moved, EditSession(o, o).apply(moved).finish())
    }
    @Test fun arrangeNoChangeGivesNoUndo() {
        val o = lay(b("a", 0, 0, S)); val s = EditSession(o, o)
        assertSame(s, s.arrange()); assertFalse(s.arrange().canUndoArrange)
    }
    @Test fun noOpEditKeepsUndo() {
        val o = lay(b("a", 6, 4, S)); val s1 = EditSession(o, o).arrange()
        assertSame(s1, s1.apply(s1.current)); assertTrue(s1.apply(s1.current).canUndoArrange)
    }
}
