package com.bydmate.app.fork.widget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SantaHatTest {
    @Test
    fun `hat shows in december when enabled`() {
        assertTrue(santaHatVisible(enabled = true, month = 12))
    }

    @Test
    fun `hat hidden outside december`() {
        for (month in 1..11) assertFalse("month $month", santaHatVisible(enabled = true, month = month))
        assertFalse(santaHatVisible(enabled = true, month = 0))
    }

    @Test
    fun `hat hidden when disabled`() {
        assertFalse(santaHatVisible(enabled = false, month = 12))
    }
}
