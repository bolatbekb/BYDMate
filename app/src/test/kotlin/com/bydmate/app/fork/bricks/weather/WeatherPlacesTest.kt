package com.bydmate.app.fork.bricks.weather

import com.bydmate.bricks.WeatherCity
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class WeatherPlacesTest {
    private val server = MockWebServer()
    @After fun stop() = server.shutdown()
    private val places get() = WeatherPlaces(OkHttpClient(), server.url("/").toString().trimEnd('/'))
    private fun fixture() = File("../bricks-core/src/test/resources/weather/open-meteo-geocoding.json").readText()

    @Test fun asksInTheAppLanguageAndRounds() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture()))
        assertEquals(WeatherCity("Moscow", 55.75, 37.62), places.find("  Москва ", "en").getOrThrow())
        val url = server.takeRequest().requestUrl!!
        assertEquals("/v1/search", url.encodedPath)
        assertEquals("Москва", url.queryParameter("name"))
        assertEquals("en", url.queryParameter("language"))
        assertEquals("5", url.queryParameter("count"))
        assertEquals(setOf("name", "count", "language", "format"), url.queryParameterNames)
    }

    @Test fun eachAppLanguageGoesOutAndOthersFallBackToEnglish() = runBlocking {
        val sent = listOf("ru", "zh-CN", "pt", "pl", "be", "de").map { tag ->
            server.enqueue(MockResponse().setBody(fixture()))
            places.find("Minsk", tag)
            server.takeRequest().requestUrl!!.queryParameter("language")
        }
        assertEquals(listOf("ru", "zh", "pt", "pl", "be", "en"), sent)
    }

    @Test fun noResultsIsNotFound() = runBlocking {
        server.enqueue(MockResponse().setBody("{\"generationtime_ms\":0.4}"))
        assertTrue(places.find("Zzz", "ru").exceptionOrNull() is WeatherPlaces.NotFound)
    }

    @Test fun networkErrorStaysNetwork() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))
        val e = places.find("Казань", "ru").exceptionOrNull()
        assertTrue("$e", e is IOException)
    }

    @Test fun blankNameAsksNothing() = runBlocking {
        assertTrue(places.find("   ", "ru").exceptionOrNull() is WeatherPlaces.NotFound)
        assertEquals(0, server.requestCount)
    }
}
