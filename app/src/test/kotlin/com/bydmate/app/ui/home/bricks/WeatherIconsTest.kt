package com.bydmate.app.ui.home.bricks

import com.bydmate.app.ui.home.bricks.wx.wxNameRes
import com.bydmate.bricks.WeatherCond
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WeatherIconsTest {
    @Test fun everyConditionHasAName() = WeatherCond.entries.forEach { c -> assertNotEquals(c.name, 0, wxNameRes(c)) }
    @Test fun namesDistinct() = assertEquals(WeatherCond.entries.size, WeatherCond.entries.map(::wxNameRes).toSet().size)
}
