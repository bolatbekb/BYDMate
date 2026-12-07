package com.bydmate.app.ui.home.graphite

import android.content.Context
import androidx.compose.ui.text.font.FontFamily
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * «Погода вместо фото»: the default and the saved toggle. The weather location itself moved to the one
 * app-wide source (`WeatherLocation`); its model/codec is covered by `WeatherLocationTest`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class GraphiteWeatherPrefsTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = ctx.getSharedPreferences("bydmate_home", Context.MODE_PRIVATE)

    @Before fun clean() {
        prefs.edit().clear().commit()
        GraphiteLookState.init(ctx)
    }

    @After fun reset() {
        prefs.edit().clear().commit()
        GraphiteLookState.init(ctx)
    }

    @Test fun offByDefault() {
        assertFalse(GraphiteLookState.weatherCard)
    }

    @Test fun toggleIsSavedAndReloaded() {
        GraphiteLookState.selectWeatherCard(ctx, true)
        assertTrue(GraphiteLookState.weatherCard)
        assertTrue(prefs.getBoolean("weather_card", false))
        GraphiteLookState.init(ctx)
        assertTrue(GraphiteLookState.weatherCard)
        GraphiteLookState.selectWeatherCard(ctx, false)
        GraphiteLookState.init(ctx)
        assertFalse(GraphiteLookState.weatherCard)
    }

    @Test fun cardTextIsInTheHomesFont() {
        assertSame(GrInter, grTextFont(GrFont.INTER))
        assertSame(FontFamily.Default, grTextFont(GrFont.DILINK))
    }
}
