package com.bydmate.app.ui.home.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClimateLevelMarksTest {
    @Test fun oneSquarePerLevelLitUpToTheLevel() {
        assertEquals(listOf(true, false), levelMarks(1, 2))
        assertEquals(listOf(true, true), levelMarks(2, 2))
        assertEquals(listOf(true, true, false), levelMarks(2, 3))
    }

    @Test fun offIsAllUnlit() {
        assertEquals(listOf(false, false), levelMarks(0, 2))
        assertEquals(listOf(false), levelMarks(0, 1))
    }

    @Test fun oneLevelSteeringIsOneSquare() {
        assertEquals(listOf(true), levelMarks(1, 1))
    }

    @Test fun aLevelAboveTheCountAddsSquares() {
        assertEquals(listOf(true, true, true), levelMarks(3, 2))
    }

    @Test fun unknownOrNotEquippedHasNoSquares() {
        assertNull(levelMarks(null, 2))
        assertNull(levelMarks(1, null))
        assertNull(levelMarks(0, 0))
    }
}
