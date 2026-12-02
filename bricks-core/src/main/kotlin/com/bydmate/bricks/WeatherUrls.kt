package com.bydmate.bricks

object WeatherUrls {
    const val OPEN_METEO = "https://api.open-meteo.com"

    /**
     * Coordinates are rounded to 2 decimals (about 1 km) for privacy. Two forecast days: today's max/min
     * needs one, but the hour strip («Сейчас» + 4 × 3 h, up to 13 h ahead) and a stale report's «now»
     * ([wxNowAt], a night offline) run into tomorrow's hours, and `forecast_days` limits hourly too.
     */
    fun openMeteo(lat: Double, lon: Double, base: String = OPEN_METEO): String {
        require(lat in -90.0..90.0 && lon in -180.0..180.0) { "coordinates out of range" }
        return "$base/v1/forecast?latitude=${coordText(lat)}&longitude=${coordText(lon)}" +
            "&current=temperature_2m,weather_code,is_day,apparent_temperature,relative_humidity_2m," +
            "wind_speed_10m,wind_gusts_10m,uv_index,precipitation_probability" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,is_day&wind_speed_unit=ms" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
            "&forecast_days=2&timeformat=unixtime&timezone=auto"
    }
}
