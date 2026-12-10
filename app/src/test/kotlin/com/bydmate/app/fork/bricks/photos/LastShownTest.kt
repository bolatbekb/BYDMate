package com.bydmate.app.fork.bricks.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a photo slider showed last, per brick, for the same source only (owner 2026-12-10, the open lag). */
class LastShownTest {
    @Test fun nothingBeforeTheFirstShow() = assertNull(LastShown<String, Int>().get("b1", "dir"))

    @Test fun theLastValueForTheSameKey() {
        val last = LastShown<String, Int>()
        last.put("b1", "dir", 3)
        last.put("b1", "dir", 4)
        assertEquals(4, last.get("b1", "dir"))
    }

    @Test fun anotherKeyGetsNothing() {
        val last = LastShown<String, Int>()
        last.put("b1", "dir", 3)
        assertNull(last.get("b1", "other dir"))
    }

    @Test fun eachBrickHasItsOwn() {
        val last = LastShown<String, Int>()
        last.put("b1", "dir", 3)
        last.put("b2", "dir", 7)
        assertEquals(3, last.get("b1", "dir"))
        assertEquals(7, last.get("b2", "dir"))
    }
}
