package com.bydmate.app.fork.bricks.weather

import com.bydmate.bricks.WeatherParseException
import com.bydmate.bricks.WeatherProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class WeatherSourcesTest {
    private val server = MockWebServer()
    @After fun stop() = server.shutdown()
    private fun body(n: String) = File("../bricks-core/src/test/resources/weather/$n").readText()
    private val http = OkHttpClient()
    private fun base() = server.url("/").toString().trimEnd('/')

    @Test fun openMeteoRoundsAndParses() = runBlocking {
        server.enqueue(MockResponse().setBody(body("open-meteo.json")))
        val r = OpenMeteoSource(http, base()).fetch(55.7558, 37.6173, 1L)
        assertEquals(-3.4, r.now.tempC, 1e-9)
        assertEquals(1L, r.fetchedAtMs)
        val path = server.takeRequest().path!!
        assertTrue(path, path.startsWith("/v1/forecast?latitude=55.76&longitude=37.62&"))
        assertTrue(path, path.contains("forecast_days=6") && path.contains("timeformat=unixtime") && path.contains("timezone=auto"))
    }

    @Test fun serverErrorIsIo() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500))
        val e = runCatching { OpenMeteoSource(http, base()).fetch(1.0, 1.0, 1L) }.exceptionOrNull()
        assertTrue("$e", e is IOException)
    }

    @Test fun emptyBodyIsIo() = runBlocking {
        server.enqueue(MockResponse().setBody(""))
        val e = runCatching { OpenMeteoSource(http, base()).fetch(1.0, 1.0, 1L) }.exceptionOrNull()
        assertTrue("$e", e is IOException)
    }

    @Test fun badBodyIsParseError() = runBlocking {
        server.enqueue(MockResponse().setBody("{\"hourly\":{}}"))
        val e = runCatching { OpenMeteoSource(http, base()).fetch(1.0, 1.0, 1L) }.exceptionOrNull()
        assertTrue("$e", e is WeatherParseException)
    }

    @Test fun badCoordinatesNeverReachTheNetwork() = runBlocking {
        val e = runCatching { OpenMeteoSource(http, base()).fetch(91.0, 1.0, 1L) }.exceptionOrNull()
        assertTrue("$e", e is IllegalArgumentException)
        assertEquals(0, server.requestCount)
    }

    @Test fun cancelFreesTheCall() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val client = OkHttpClient()
        val job = launch(Dispatchers.Default) { OpenMeteoSource(client, base()).fetch(1.0, 1.0, 1L) }
        assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
        assertEquals(1, client.dispatcher.runningCallsCount())
        withTimeout(5_000) { job.cancelAndJoin() }
        withTimeout(5_000) { while (client.dispatcher.runningCallsCount() > 0) delay(20) }
        assertEquals(0, client.dispatcher.runningCallsCount())
    }

    @Test fun sourceForEveryProvider() {
        WeatherProvider.entries.forEach { assertTrue(weatherSource(it, http) is OpenMeteoSource) }
    }
}
