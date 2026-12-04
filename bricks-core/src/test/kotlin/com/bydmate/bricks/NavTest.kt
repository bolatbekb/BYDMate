package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavTest {
    @Test fun turns() {
        assertNull(navTurn(0))
        assertEquals(
            listOf(
                NavTurn.LEFT, NavTurn.RIGHT, NavTurn.SLIGHT_LEFT, NavTurn.SLIGHT_RIGHT, NavTurn.HARD_LEFT, NavTurn.HARD_RIGHT,
                NavTurn.UTURN, NavTurn.UTURN_RIGHT, NavTurn.STRAIGHT, NavTurn.ROUNDABOUT, NavTurn.ROUNDABOUT, NavTurn.ROUNDABOUT,
                NavTurn.ROUNDABOUT, NavTurn.ARRIVE, NavTurn.OTHER, NavTurn.OTHER,
            ),
            listOf(1, 2, 3, 4, 7, 8, 9, 10, 11, 13, 24, 27, 34, 48, 45, 99).map(::navTurn),
        )
    }

    @Test fun distances() {
        assertNull(navDistance(0)); assertNull(navDistance(-5))
        assertEquals(NavDistance(350.0, false, 0), navDistance(347)); assertEquals(NavDistance(990.0, false, 0), navDistance(994))
        assertEquals(NavDistance(1.0, true, 1), navDistance(995)); assertEquals(NavDistance(1.23, true, 1), navDistance(1234))
        assertEquals(NavDistance(13.0, true, 0), navDistance(12_600))
    }

    @Test fun showBySize() = assertEquals(
        listOf(
            NavShow(false, false), NavShow(false, false), NavShow(true, false), NavShow(true, false), NavShow(false, false),
            NavShow(true, false), NavShow(true, false), NavShow(true, false), NavShow(true, true), NavShow(true, true), NavShow(true, true),
        ),
        BrickSize.entries.map(::navShow),
    )

    @Test fun activeAndArrival() {
        assertFalse(navActive(null)); assertFalse(navActive(NavInfo(true, 0, 0, "", 0, 0))); assertTrue(navActive(NavInfo(true, 1, 0, "", 0, 0)))
        assertEquals(1_600_000L, navArrivalMs(1_000_000L, 600)); assertNull(navArrivalMs(1_000_000L, 0))
    }
}
