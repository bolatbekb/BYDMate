package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.NavDistance
import com.bydmate.bricks.NavTurn
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavIconsTest {
    @Test fun rightsMirrorLefts() {
        assertEquals(navIconRes(NavTurn.LEFT), navIconRes(NavTurn.RIGHT)); assertTrue(navIconMirrored(NavTurn.RIGHT)); assertFalse(navIconMirrored(NavTurn.LEFT))
        assertEquals(navIconRes(NavTurn.STRAIGHT), navIconRes(NavTurn.OTHER))
        assertEquals(navIconRes(NavTurn.UTURN), navIconRes(NavTurn.UTURN_RIGHT))
        assertTrue(navIconMirrored(NavTurn.UTURN_RIGHT)); assertFalse(navIconMirrored(NavTurn.UTURN))
    }
    @Test fun distanceText() {
        assertEquals("1,2 км", navDistanceText(NavDistance(1.23, true, 1), "м", "км", Locale.forLanguageTag("ru")))
        assertEquals("350 m", navDistanceText(NavDistance(350.0, false, 0), "m", "km", Locale.US))
        assertEquals("13 km", navDistanceText(NavDistance(13.0, true, 0), "m", "km", Locale.US))
    }
}
