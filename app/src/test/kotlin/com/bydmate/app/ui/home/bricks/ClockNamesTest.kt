package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.ClockStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockNamesTest {
    @Test fun everyStyleHasItsOwnName() {
        val res = ClockStyle.entries.map(::clockStyleRes)
        assertEquals(ClockStyle.entries.size, res.toSet().size); assertTrue(res.none { it == 0 })
    }
}
