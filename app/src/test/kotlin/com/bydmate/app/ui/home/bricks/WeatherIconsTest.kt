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
}
