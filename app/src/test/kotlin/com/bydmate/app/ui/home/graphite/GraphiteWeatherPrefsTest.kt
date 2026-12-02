package com.bydmate.app.ui.home.graphite

import android.content.Context
import androidx.compose.ui.text.font.FontFamily
import androidx.test.core.app.ApplicationProvider
import com.bydmate.bricks.WeatherCity
import com.bydmate.bricks.WeatherQuery
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** «Погода вместо фото» and the card's city: defaults, the saved prefs and their codec. */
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

    @Test fun offAndNoCityByDefault() {
        assertFalse(GraphiteLookState.weatherCard)
        assertNull(GraphiteLookState.weatherCity)
        // No city: the card asks for the GPS place, the brick's «auto» query.
        assertEquals(WeatherQuery(null).key, WeatherQuery(GraphiteLookState.weatherCity).key)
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

    @Test fun cityRoundTripsAndClears() {
        val kazan = WeatherCity("Казань", 55.7887, 49.1221)
        GraphiteLookState.selectWeatherCity(ctx, kazan)
        assertEquals(kazan, GraphiteLookState.weatherCity)
        assertEquals("Казань", prefs.getString("weather_city_name", null))
        GraphiteLookState.init(ctx)
        assertEquals(kazan, GraphiteLookState.weatherCity)

        GraphiteLookState.selectWeatherCity(ctx, null)
        assertNull(GraphiteLookState.weatherCity)
        assertFalse(prefs.contains("weather_city_name"))
        assertFalse(prefs.contains("weather_city_lat"))
        assertFalse(prefs.contains("weather_city_lon"))
        GraphiteLookState.init(ctx)
        assertNull(GraphiteLookState.weatherCity)
    }

    @Test fun codecDropsBrokenCities() {
        assertEquals(WeatherCity("Минск", 53.9, 27.5667), weatherCityOf("Минск", "53.9", "27.5667"))
        assertEquals(WeatherCity("S", -33.87, 151.21), weatherCityOf("S", "-33.87", "151.21"))
        assertNull(weatherCityOf(null, "53.9", "27.5"))
        assertNull(weatherCityOf(" ", "53.9", "27.5"))
        assertNull(weatherCityOf("Минск", null, "27.5"))
        assertNull(weatherCityOf("Минск", "53.9", "east"))
        assertNull(weatherCityOf("Минск", "91", "27.5"))
        assertNull(weatherCityOf("Минск", "53.9", "181"))
        assertNull(weatherCityOf("Минск", "NaN", "27.5"))
    }

    @Test fun cardTextIsInTheHomesFont() {
        assertSame(GrInter, grTextFont(GrFont.INTER))
        assertSame(FontFamily.Default, grTextFont(GrFont.DILINK))
    }
}
