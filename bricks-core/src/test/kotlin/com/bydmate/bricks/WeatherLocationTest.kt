package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WeatherLocationTest {
    private val kazan = WeatherCity("Казань", 55.79, 49.12)
    private val gps = WeatherLocationSetting(WeatherMode.GPS, null)
    private val city = WeatherLocationSetting(WeatherMode.CITY, kazan)

    @Test fun queryIsAutoInGpsModeAndCityInCityMode() {
        assertNull(gps.query().city)
        assertEquals("open-meteo|auto", gps.query().key)
        // mode wins over a stray city
        assertNull(WeatherLocationSetting(WeatherMode.GPS, kazan).query().city)
        assertEquals(kazan, city.query().city)
        assertNotEquals("open-meteo|auto", city.query().key)
    }

    @Test fun fixForDropsGpsInCityMode() {
        assertEquals(12.0 to 34.0, gps.fixFor(12.0 to 34.0))
        assertNull(gps.fixFor(null))
        assertNull(city.fixFor(12.0 to 34.0)) // city mode ignores GPS (decision A)
    }

    @Test fun seedFromGraphiteCityElseGps() {
        assertEquals(WeatherLocationSetting(WeatherMode.CITY, kazan), seedLocation(kazan))
        assertEquals(WeatherLocationSetting(WeatherMode.GPS, null), seedLocation(null))
    }

    @Test fun codecRoundTrips() {
        assertEquals(gps, WeatherLocationCodec.decode(WeatherLocationCodec.encode(gps)))
        assertEquals(city, WeatherLocationCodec.decode(WeatherLocationCodec.encode(city)))
    }

    @Test fun cityOfParsesOrNull() {
        assertEquals(kazan, cityOf("Казань", "55.79", "49.12"))
        assertNull(cityOf(null, "55.79", "49.12"))
        assertNull(cityOf(" ", "55.79", "49.12"))
        assertNull(cityOf("X", "nope", "49.12"))
        assertNull(cityOf("X", "999", "0")) // out of range
    }

    @Test fun codecDecodesGarbageToGps() {
        assertEquals(gps, WeatherLocationCodec.decode(null))
        assertEquals(gps, WeatherLocationCodec.decode(""))
        assertEquals(gps, WeatherLocationCodec.decode("rubbish|x"))
        assertEquals(gps, WeatherLocationCodec.decode("L1|CITY|999|0|Город")) // out-of-range coords
        assertEquals(gps, WeatherLocationCodec.decode("L1|CITY|55.79|49.12|")) // blank name
    }
}
