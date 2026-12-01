package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class GeocodingTest {
    private fun res(n: String) = javaClass.getResource("/weather/$n")!!.readText()

    @Test fun firstValidResultRoundedNameOnly() {
        assertEquals(WeatherCity("Moscow", 55.75, 37.62), OpenMeteoGeocoding.parse(res("open-meteo-geocoding.json"), "Москва"))
    }
    @Test fun noResultsIsNull() {
        assertNull(OpenMeteoGeocoding.parse("""{"generationtime_ms":0.5}""", "Zzz"))
        assertNull(OpenMeteoGeocoding.parse("""{"results":[]}""", "Zzz"))
        assertNull(OpenMeteoGeocoding.parse("""{"results":[{"name":"X","latitude":91.0,"longitude":1.0}]}""", "X"))
    }
    @Test fun blankNameFallsBackToTheQuery() {
        assertEquals(WeatherCity("Тверь", 1.0, 2.0),
            OpenMeteoGeocoding.parse("""{"results":[{"name":" ","latitude":1.0,"longitude":2.0}]}""", " Тверь "))
    }
    @Test fun badBodyThrows() {
        assertThrows(WeatherParseException::class.java) { OpenMeteoGeocoding.parse("not json", "X") }
    }
    @Test fun languageIsTheAppOneOrEnglish() {
        assertEquals(listOf("ru", "en", "zh", "pt", "pl", "be", "en", "en"),
            listOf("ru", "en", "zh-CN", "pt_BR", "PL", "be", "de", "").map(OpenMeteoGeocoding::language))
    }
    @Test fun urlSendsNameLanguageAndSmallCount() {
        assertEquals("https://geocoding-api.open-meteo.com/v1/search?name=S%C3%A3o+Paulo&count=5&language=pt&format=json",
            OpenMeteoGeocoding.url("São Paulo", "pt"))
    }
}
