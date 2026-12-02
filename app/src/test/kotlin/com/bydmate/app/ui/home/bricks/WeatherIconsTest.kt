package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.WeatherCond
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WeatherIconsTest {
    @Test fun everyConditionHasIconsAndName() = WeatherCond.entries.forEach { c ->
        assertNotEquals(c.name, 0, wxIconRes(c, true)); assertNotEquals(c.name, 0, wxIconRes(c, false)); assertNotEquals(c.name, 0, wxNameRes(c))
    }
    @Test fun clearAndPartlyHaveNightIcons() {
        assertNotEquals(wxIconRes(WeatherCond.CLEAR, true), wxIconRes(WeatherCond.CLEAR, false))
        assertNotEquals(wxIconRes(WeatherCond.PARTLY, true), wxIconRes(WeatherCond.PARTLY, false))
        assertEquals(wxIconRes(WeatherCond.RAIN, true), wxIconRes(WeatherCond.RAIN, false))
    }
    @Test fun namesDistinct() = assertEquals(WeatherCond.entries.size, WeatherCond.entries.map(::wxNameRes).toSet().size)
    @Test fun colorIconsDistinctFromMono() = WeatherCond.entries.forEach { c ->
        listOf(true, false).forEach { day ->
            val col = wxIconRes(c, day, true)
            assertNotEquals(c.name, 0, col)
            assertNotEquals(c.name, wxIconRes(c, day, false), col)
        }
    }
    @Test fun colorIconsKeepNightVariants() {
        assertNotEquals(wxIconRes(WeatherCond.CLEAR, true, true), wxIconRes(WeatherCond.CLEAR, false, true))
        assertNotEquals(wxIconRes(WeatherCond.PARTLY, true, true), wxIconRes(WeatherCond.PARTLY, false, true))
    }
}
