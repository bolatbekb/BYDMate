package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TankTest {
    @Test fun litresAndToFull() {
        assertEquals(38.4, tankLitres(64, 60.0)!!, 1e-9)
        assertEquals(21.6, tankToFull(64, 60.0)!!, 1e-9)
    }
    @Test fun emptyAndFull() {
        assertEquals(0.0, tankLitres(0, 60.0)!!, 1e-9)
        assertEquals(60.0, tankToFull(0, 60.0)!!, 1e-9)
        assertEquals(0.0, tankToFull(100, 60.0)!!, 1e-9)
    }
    @Test fun outOfRangePercentIsClamped() {
        assertEquals(60.0, tankLitres(130, 60.0)!!, 1e-9)
        assertEquals(0.0, tankLitres(-5, 60.0)!!, 1e-9)
    }
    @Test fun unknownIsNull() {
        assertNull(tankLitres(null, 60.0)); assertNull(tankLitres(50, null)); assertNull(tankLitres(50, 0.0))
        assertNull(tankToFull(null, 60.0)); assertNull(tankToFull(50, null))
    }
    @Test fun needsTheTankSize() =
        assertEquals(setOf(ExtraNeed.RANGE), extraNeeds(setOf("phev.fuelLitres", "phev.fuelToFull")))
}
