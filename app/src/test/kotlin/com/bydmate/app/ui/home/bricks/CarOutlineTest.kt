package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.MetricValue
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

    @Test fun tyreMarksUnknownAndDeviating() {
        assertEquals(listOf(Mark.OK, Mark.OK, Mark.UNKNOWN, Mark.OPEN), tyreMarks(listOf(240.0, 240.0, null, 200.0)))
        assertEquals(List(4) { Mark.UNKNOWN }, tyreMarks(listOf(null, null, null, null)))
    }

    @Test fun lidAndBeltMarks() {
        assertEquals(Mark.UNKNOWN, lidMark(null)); assertEquals(Mark.OPEN, lidMark(MetricValue.Flag(true)))
        assertEquals(Mark.OK, lidMark(MetricValue.Flag(false)))
        assertEquals(Mark.UNKNOWN, beltsMark(null)); assertEquals(Mark.OK, beltsMark(0)); assertEquals(Mark.ALERT, beltsMark(2))
    }
}
