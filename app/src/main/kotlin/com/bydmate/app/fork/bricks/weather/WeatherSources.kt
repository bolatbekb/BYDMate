package com.bydmate.app.fork.bricks.weather

import com.bydmate.bricks.WeatherProvider
import com.bydmate.bricks.WeatherReport
import com.bydmate.bricks.WeatherUrls
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * One forecast for a place. Throws [IOException] on the network or a non-2xx answer,
 * [com.bydmate.bricks.WeatherParseException] on a body it cannot read, and
 * [IllegalArgumentException] on coordinates out of range (no request is made then; the refresher
 * never asks for such a place, see [com.bydmate.bricks.WeatherQuery.place]).
 */
fun interface WeatherSource {
    suspend fun fetch(lat: Double, lon: Double, nowMs: Long): WeatherReport
}

/**
 * Open-Meteo (keyless): the brick's own request (hourly + 6 days), built and parsed in core. The call
 * runs on OkHttp's own threads and is cancelled with the coroutine, so a cancelled refresh frees it.
 */
class OpenMeteoSource(private val http: OkHttpClient, private val base: String = WeatherUrls.OPEN_METEO) : WeatherSource {
    override suspend fun fetch(lat: Double, lon: Double, nowMs: Long): WeatherReport {
        val call = http.newCall(Request.Builder().url(WeatherUrls.openMeteo(lat, lon, base)).build())
        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = cont.resumeWithException(e)

                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use { resp ->
                            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                            val body = resp.body?.string().takeUnless { it.isNullOrBlank() } ?: throw IOException("empty body")
                            WeatherProvider.OPEN_METEO.parse(body, nowMs)
                        }
                    }
                    result.fold({ cont.resume(it) }, { cont.resumeWithException(it) })
                }
            })
        }
    }
}

fun weatherSource(p: WeatherProvider, http: OkHttpClient): WeatherSource = when (p) {
    WeatherProvider.OPEN_METEO -> OpenMeteoSource(http)
}
