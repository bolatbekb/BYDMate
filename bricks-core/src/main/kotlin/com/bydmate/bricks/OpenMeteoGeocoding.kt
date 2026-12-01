package com.bydmate.bricks

import org.json.JSONException
import org.json.JSONObject
import java.net.URLEncoder

/** The «Найти» city search of the weather brick: Open-Meteo geocoding (keyless), names in the app language. */
object OpenMeteoGeocoding {
    const val BASE = "https://geocoding-api.open-meteo.com"
    private const val COUNT = 5
    private val LANGUAGES = setOf("ru", "en", "zh", "pt", "pl", "be")

    /** The app language tag (`zh-CN`, `pt_BR`, …) as Open-Meteo's lower-case code; English for any other. */
    fun language(tag: String): String =
        tag.lowercase().substringBefore('-').substringBefore('_').takeIf { it in LANGUAGES } ?: "en"

    /** Only the name the user typed, a small count and the language go out. */
    fun url(name: String, language: String, base: String = BASE): String =
        // The String-charset overload: URLEncoder.encode(String, Charset) is Java 10+, missing on Android 12.
        "$base/v1/search?name=${URLEncoder.encode(name, "UTF-8")}&count=$COUNT" +
            "&language=$language&format=json"

    /**
     * The first result with valid coordinates, rounded to 2 decimals (about 1 km); its `name` only
     * (a blank one falls back to [query]). Null when there is none; [WeatherParseException] on a bad body.
     */
    fun parse(body: String, query: String): WeatherCity? = try {
        val results = JSONObject(body).optJSONArray("results")
        (0 until (results?.length() ?: 0)).asSequence()
            .mapNotNull { results!!.optJSONObject(it) }
            .filter { it.has("latitude") && it.has("longitude") }
            .map { Triple(it.optString("name").trim(), it.getDouble("latitude"), it.getDouble("longitude")) }
            .firstOrNull { (_, lat, lon) -> validPlace(lat, lon) }
            ?.let { (name, lat, lon) -> WeatherCity(name.ifEmpty { query.trim() }, round2(lat), round2(lon)) }
    } catch (e: JSONException) {
        throw WeatherParseException("bad Open-Meteo geocoding body", e)
    }
}
