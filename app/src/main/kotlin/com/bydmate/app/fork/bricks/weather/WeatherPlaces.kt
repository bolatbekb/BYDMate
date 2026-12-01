package com.bydmate.app.fork.bricks.weather

import com.bydmate.app.agent.WeatherClient
import com.bydmate.bricks.WeatherCity
import kotlin.math.roundToLong

/**
 * The one adapter over the author's [WeatherClient] (keyless Open-Meteo geocoding, Russian names).
 * The agent's behaviour is untouched; coordinates come back rounded to 2 decimals (about 1 km).
 */
class WeatherPlaces(private val client: WeatherClient) {
    /** No such city (or a blank name): an answer, not a network failure. */
    class NotFound : Exception("city not found")

    suspend fun find(city: String): Result<WeatherCity> {
        val name = city.trim()
        if (name.isEmpty()) return Result.failure(NotFound())
        return client.geocode(name).fold(
            onSuccess = { p ->
                if (!validCoords(p.lat, p.lon)) {
                    Result.failure(NotFound())
                } else {
                    Result.success(WeatherCity(p.name.trim().ifEmpty { name }, round2(p.lat), round2(p.lon)))
                }
            },
            onFailure = { e -> Result.failure(if (e is WeatherClient.UserError) NotFound() else e) },
        )
    }

    private fun validCoords(lat: Double, lon: Double) =
        lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

    private fun round2(x: Double): Double = (x * HUNDRED).roundToLong() / HUNDRED

    private companion object {
        const val HUNDRED = 100.0
    }
}
