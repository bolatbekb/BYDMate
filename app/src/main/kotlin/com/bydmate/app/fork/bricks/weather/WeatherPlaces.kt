package com.bydmate.app.fork.bricks.weather

import com.bydmate.bricks.OpenMeteoGeocoding
import com.bydmate.bricks.WeatherCity
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient

/**
 * The brick's own city search (Open-Meteo geocoding, keyless) with names in the app language; the
 * author's agent geocoding is untouched. Built and parsed in core: name only, coordinates rounded to
 * 2 decimals (about 1 km).
 */
class WeatherPlaces(private val http: OkHttpClient, private val base: String = OpenMeteoGeocoding.BASE) {
    /** No such city (or a blank name): an answer, not a network failure. */
    class NotFound : Exception("city not found")

    /** [languageTag] is the app language (`ru`, `zh-CN`, …); one Open-Meteo lacks becomes English. */
    suspend fun find(city: String, languageTag: String): Result<WeatherCity> {
        val name = city.trim()
        if (name.isEmpty()) return Result.failure(NotFound())
        val url = OpenMeteoGeocoding.url(name, OpenMeteoGeocoding.language(languageTag), base)
        return try {
            Result.success(http.getBody(url) { OpenMeteoGeocoding.parse(it, name) } ?: throw NotFound())
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // NotFound, IOException, WeatherParseException, or anything OkHttp throws.
            Result.failure(e)
        }
    }
}
