package com.bydmate.app.fork.bricks

import com.bydmate.app.fork.bricks.nav.demoNav
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoNavTest {
    @Test fun demoCycle() {
        assertEquals(1, demoNav(0).code); assertEquals(800, demoNav(0).distanceM); assertTrue(demoNav(0).active)
        assertEquals(11, demoNav(45_000).code); assertEquals(13, demoNav(90_000).code); assertEquals(2, demoNav(135_000).code)
        assertEquals(demoNav(0), demoNav(180_000))
    }
}
