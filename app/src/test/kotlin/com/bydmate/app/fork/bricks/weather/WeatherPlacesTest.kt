package com.bydmate.app.fork.bricks.weather

import com.bydmate.app.agent.WeatherClient
import com.bydmate.bricks.WeatherCity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class WeatherPlacesTest {
    private val client = mockk<WeatherClient>()

    @Test fun roundsToTwoDecimals() = runBlocking {
        coEvery { client.geocode("Москва") } returns Result.success(WeatherClient.GeoPoint(55.75583, 37.61730, "Москва"))
        assertEquals(WeatherCity("Москва", 55.76, 37.62), WeatherPlaces(client).find("  Москва ").getOrThrow())
    }

    @Test fun userErrorIsNotFound() = runBlocking {
        coEvery { client.geocode(any()) } returns Result.failure(WeatherClient.UserError("город не найден"))
        assertTrue(WeatherPlaces(client).find("Zzz").exceptionOrNull() is WeatherPlaces.NotFound)
    }

    @Test fun networkErrorStaysNetwork() = runBlocking {
        coEvery { client.geocode(any()) } returns Result.failure(WeatherClient.HttpError(503))
        val e = WeatherPlaces(client).find("Казань").exceptionOrNull()
        assertTrue("$e", e is IOException && e !is WeatherPlaces.NotFound)
    }

    @Test fun blankNameAsksNothing() = runBlocking {
        assertTrue(WeatherPlaces(client).find("   ").exceptionOrNull() is WeatherPlaces.NotFound)
        coVerify(exactly = 0) { client.geocode(any()) }
    }

    @Test fun emptyNameFallsBackToTheQuery() = runBlocking {
        coEvery { client.geocode(any()) } returns Result.success(WeatherClient.GeoPoint(1.0, 2.0, ""))
        assertEquals("Тверь", WeatherPlaces(client).find("Тверь").getOrThrow().name)
    }
}
