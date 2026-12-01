package com.bydmate.bricks

object WeatherUrls {
    const val OPEN_METEO = "https://api.open-meteo.com"

    /** Coordinates are rounded to 2 decimals (about 1 km) for privacy. */
    fun openMeteo(lat: Double, lon: Double, base: String = OPEN_METEO): String {
        require(lat in -90.0..90.0 && lon in -180.0..180.0) { "coordinates out of range" }
        return "$base/v1/forecast?latitude=${coordText(lat)}&longitude=${coordText(lon)}" +
            "&current=temperature_2m,weather_code,is_day" +
            "&hourly=temperature_2m,weather_code" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
            "&forecast_days=6&timeformat=unixtime&timezone=auto"
    }
}
