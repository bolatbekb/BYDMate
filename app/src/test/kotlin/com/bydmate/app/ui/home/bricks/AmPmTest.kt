package com.bydmate.app.ui.home.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AmPmTest {
    @Test fun chinesePutsTheMarkFirst() {
        assertEquals("下午3", withAmPm("3", "下午", "zh"))
        assertEquals("上午9:05", withAmPm("9:05", "上午", "zh"))
        assertTrue(amPmFirst("zh"))
    }

    @Test fun otherLanguagesPutItAfter() {
        for (lang in listOf("ru", "en", "pt", "pl", "be")) {
            assertEquals("3:05 PM", withAmPm("3:05", "PM", lang))
            assertFalse(amPmFirst(lang))
        }
    }

    @Test fun noMarkOnA24HourClock() {
        assertEquals("15:05", withAmPm("15:05", null, "zh"))
        assertEquals("15:05", withAmPm("15:05", null, "ru"))
    }
}
