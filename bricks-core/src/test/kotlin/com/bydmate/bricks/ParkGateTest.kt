package com.bydmate.bricks

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParkGateTest {
    @Test fun parkGateTable() {
        assertTrue(ParkGate.canEnter(1, null)); assertTrue(ParkGate.canEnter(1, 30)); assertTrue(ParkGate.canEnter(4, 0)); assertTrue(ParkGate.canEnter(null, 0))
        assertFalse(ParkGate.canEnter(4, 5)); assertFalse(ParkGate.canEnter(null, null)); assertFalse(ParkGate.canEnter(4, null)); assertFalse(ParkGate.canEnter(null, 5))
        assertTrue(ParkGate.mustLeave(4, 5)); assertTrue(ParkGate.mustLeave(null, 5))
        assertFalse(ParkGate.mustLeave(1, 5)); assertFalse(ParkGate.mustLeave(4, 0)); assertFalse(ParkGate.mustLeave(4, null)); assertFalse(ParkGate.mustLeave(null, null))
    }
}
