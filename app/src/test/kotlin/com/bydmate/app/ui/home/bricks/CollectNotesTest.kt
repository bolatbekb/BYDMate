package com.bydmate.app.ui.home.bricks

import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.edit.collectNoteRes
import com.bydmate.bricks.Collect
import org.junit.Assert.assertEquals
import org.junit.Test

class CollectNotesTest {
    @Test fun everyCollectHasItsOwnNote() {
        assertEquals(R.string.bricks_collect_cells, collectNoteRes(Collect.CELLS))
        assertEquals(R.string.bricks_collect_dtc, collectNoteRes(Collect.DTC_SCAN))
        assertEquals(Collect.entries.size, Collect.entries.map(::collectNoteRes).toSet().size)
    }
}
