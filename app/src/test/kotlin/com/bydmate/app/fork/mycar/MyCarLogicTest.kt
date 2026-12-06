package com.bydmate.app.fork.mycar

import com.bydmate.app.fork.alerts.fakePrefs
import org.junit.Assert.assertEquals
import org.junit.Test

class MyCarLogicTest {

    // --- MyCarSettings ---

    @Test fun `car name round-trips and starts empty`() {
        val s = MyCarSettings(fakePrefs())
        assertEquals("", s.carName.value)
        s.setCarName("Барс")
        assertEquals("Барс", s.carName.value)
    }
}
