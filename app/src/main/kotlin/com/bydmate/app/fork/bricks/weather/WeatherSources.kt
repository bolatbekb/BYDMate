package com.bydmate.app.fork.bricks.weather

import com.bydmate.bricks.WeatherProvider
import com.bydmate.bricks.WeatherReport
import com.bydmate.bricks.WeatherUrls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * One forecast for a place. Throws [IOException] on the network or a non-2xx answer,
 * [com.bydmate.bricks.WeatherParseException] on a body it cannot read, and
 * [IllegalArgumentException] on coordinates out of range (no request is made then).
 */
fun interface WeatherSource {
    suspend fun fetch(lat: Double, lon: Double, nowMs: Long): WeatherReport
}

/** Open-Meteo (keyless): the brick's own request (hourly + 6 days), built and parsed in core. */
class OpenMeteoSource(private val http: OkHttpClient, private val base: String = WeatherUrls.OPEN_METEO) : WeatherSource {
    override suspend fun fetch(lat: Double, lon: Double, nowMs: Long): WeatherReport {
        val url = WeatherUrls.openMeteo(lat, lon, base)
        return withContext(Dispatchers.IO) {
            http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                val body = resp.body?.string().takeUnless { it.isNullOrBlank() } ?: throw IOException("empty body")
                WeatherProvider.OPEN_METEO.parse(body, nowMs)
            }
        }
    }
}

fun weatherSource(p: WeatherProvider, http: OkHttpClient): WeatherSource = when (p) {
    WeatherProvider.OPEN_METEO -> OpenMeteoSource(http)
}
