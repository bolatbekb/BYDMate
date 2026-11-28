package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Test

class ReservePctTest {
    @Test fun default() {
        assertEquals(18, parseReservePct(null))
        assertEquals(18, parseReservePct(""))
        assertEquals(18, parseReservePct("abc"))
    }

    @Test fun parsed() {
        assertEquals(18, parseReservePct("18"))
        assertEquals(0, parseReservePct("0"))
        assertEquals(25, parseReservePct("25"))
    }

    @Test fun clamped() {
        assertEquals(40, parseReservePct("99"))
        assertEquals(0, parseReservePct("-5"))
    }
}
