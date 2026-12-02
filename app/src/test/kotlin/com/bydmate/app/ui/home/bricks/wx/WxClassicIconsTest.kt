package com.bydmate.app.ui.home.bricks.wx

import com.bydmate.app.R
import com.bydmate.bricks.WeatherCond
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WxClassicIconsTest {
    /** The `bricks_wx_*` drawables by id. */
    private val drawables: Map<Int, String> = R.drawable::class.java.fields
        .filter { it.name.startsWith("bricks_wx_") }
        .associate { it.getInt(null) to it.name }

    @Test fun twentySixClassicDrawables() = assertEquals(26, drawables.size)

    @Test fun everyConditionDayNightAndColourHasItsDrawable() {
        for (c in WeatherCond.entries) for (day in listOf(true, false)) for (color in listOf(true, false)) {
            val name = drawables[wxClassicIconRes(c, day, color)]
            assertNotNull("$c day=$day color=$color", name)
            assertEquals("$c day=$day color=$color: $name", color, name!!.endsWith("_color"))
        }
    }

    @Test fun mappingAs4602() {
        fun n(c: WeatherCond, day: Boolean = true, color: Boolean = false) = drawables[wxClassicIconRes(c, day, color)]
        assertEquals("bricks_wx_clear_day", n(WeatherCond.CLEAR))
        assertEquals("bricks_wx_clear_night_color", n(WeatherCond.CLEAR, day = false, color = true))
        assertEquals("bricks_wx_partly_night", n(WeatherCond.PARTLY, day = false))
        assertEquals("bricks_wx_cloudy", n(WeatherCond.CLOUDY, day = false))
        assertEquals("bricks_wx_sleet", n(WeatherCond.SLEET))
        assertEquals("bricks_wx_showers_color", n(WeatherCond.SHOWERS, color = true))
        assertEquals("bricks_wx_thunder", n(WeatherCond.THUNDER_HAIL))
        assertEquals("bricks_wx_thunder_color", n(WeatherCond.THUNDER_HAIL, day = false, color = true))
        assertEquals("bricks_wx_unknown", n(WeatherCond.UNKNOWN))
    }

    @Test fun everyDrawableIsUsed() {
        val used = WeatherCond.entries.flatMap { c ->
            listOf(true, false).flatMap { d -> listOf(true, false).map { k -> wxClassicIconRes(c, d, k) } }
        }.toSet()
        assertTrue(drawables.keys - used == emptySet<Int>())
    }
}
