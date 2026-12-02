package com.bydmate.app.ui.home.bricks.wx

import androidx.compose.ui.graphics.Color
import com.bydmate.bricks.UvLevel
import com.bydmate.bricks.WxAlert
import com.bydmate.bricks.WxMood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WxColorsTest {
    @Test fun sunGlowAndDot() {
        assertEquals(listOf(WxGlow(Color(255, 170, 40), 0.28f, right = false)), moodGlow(WxMood.SUN))
        assertEquals(Color(0xFFFFB22E), moodDot(WxMood.SUN))
    }

    @Test fun partlyDayHasTwoGlowsTheBlueOneRight() {
        assertEquals(
            listOf(WxGlow(Color(255, 196, 90), 0.18f, right = false), WxGlow(Color(120, 170, 255), 0.10f, right = true)),
            moodGlow(WxMood.PARTLY_DAY),
        )
        assertEquals(Color(0xFFFFC85A), moodDot(WxMood.PARTLY_DAY))
    }

    @Test fun mockupMoods() {
        assertEquals(listOf(WxGlow(Color(70, 150, 255), 0.24f, false)), moodGlow(WxMood.RAIN))
        assertEquals(Color(0xFF4DA3FF), moodDot(WxMood.RAIN))
        assertEquals(listOf(WxGlow(Color(150, 110, 255), 0.26f, false)), moodGlow(WxMood.STORM))
        assertEquals(Color(0xFFA48CFF), moodDot(WxMood.STORM))
        assertEquals(listOf(WxGlow(Color(140, 210, 255), 0.22f, false)), moodGlow(WxMood.SNOW))
        assertEquals(Color(0xFF8FDCFF), moodDot(WxMood.SNOW))
        assertEquals(listOf(WxGlow(Color(120, 130, 255), 0.24f, false)), moodGlow(WxMood.CLEAR_NIGHT))
        assertEquals(Color(0xFF9CA8FF), moodDot(WxMood.CLEAR_NIGHT))
    }

    @Test fun moodsWithoutMockup() {
        assertEquals(listOf(WxGlow(Color(120, 170, 255), 0.10f, true)), moodGlow(WxMood.OVERCAST))
        assertEquals(Color(0xFFC9CFD8), moodDot(WxMood.OVERCAST))
        assertEquals(moodGlow(WxMood.CLEAR_NIGHT), moodGlow(WxMood.CLOUDY_NIGHT))
        assertEquals(Color(0xFF9CA8FF), moodDot(WxMood.CLOUDY_NIGHT))
    }

    @Test fun noneHasNoGlowAndAGreyDot() {
        assertTrue(moodGlow(WxMood.NONE).isEmpty())
        assertEquals(Color(0xFF8E95A1), moodDot(WxMood.NONE))
    }

    @Test fun onlyClearNightHasStars() =
        WxMood.entries.forEach { assertEquals(it.name, it == WxMood.CLEAR_NIGHT, moodStars(it)) }

    @Test fun alertChipColours() {
        assertEquals(Color(255, 120, 72).copy(alpha = 0.16f) to Color(0xFFFFA47E), alertColors(WxAlert.Storm(0L)))
        assertEquals(Color(255, 178, 46).copy(alpha = 0.14f) to Color(0xFFFFC266), alertColors(WxAlert.Ice))
        assertEquals(Color(110, 210, 255).copy(alpha = 0.13f) to Color(0xFF92DDFF), alertColors(WxAlert.Frost))
        assertEquals(Color(77, 163, 255).copy(alpha = 0.15f) to Color(0xFF8CC4FF), alertColors(WxAlert.Precip(90)))
        assertEquals(Color(255, 255, 255).copy(alpha = 0.07f) to Color(0xFFC9CFD8), alertColors(WxAlert.Gusts(11)))
        assertEquals(Color(255, 178, 46).copy(alpha = 0.14f) to Color(0xFFFFC266), alertColors(WxAlert.Uv(7, UvLevel.HIGH)))
    }
}
