package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.SeatState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarOutlineTest {
    @Test fun marks() {
        assertEquals(Mark.OPEN, doorMark(1.0)); assertEquals(Mark.OK, doorMark(0.0)); assertEquals(Mark.UNKNOWN, doorMark(null))
        assertEquals(Mark.ALERT, seatMark(SeatState.UNBUCKLED)); assertEquals(Mark.EMPTY, seatMark(SeatState.EMPTY))
        assertEquals(Mark.OK, seatMark(SeatState.BUCKLED))
        assertEquals(Mark.OK, seatMark(SeatState.OCCUPIED)); assertEquals(Mark.UNKNOWN, seatMark(SeatState.UNKNOWN))
    }

    @Test fun outlineInsideViewport() = (CarOutline.wheels + CarOutline.doors + CarOutline.seats + CarOutline.frunk + CarOutline.trunk).forEach {
        assertTrue("$it", it.left >= 0f && it.top >= 0f && it.right <= CarOutline.W && it.bottom <= CarOutline.H && it.width > 0f && it.height > 0f)
    }

    @Test fun fourWheelsFourDoorsFiveSeats() {
        assertEquals(4, CarOutline.wheels.size); assertEquals(4, CarOutline.doors.size); assertEquals(5, CarOutline.seats.size)
    }
}
