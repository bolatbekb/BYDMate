package com.bydmate.app.ui.home.bricks.wx

import androidx.annotation.DrawableRes
import com.bydmate.app.R
import com.bydmate.bricks.WeatherCond

/**
 * The classic (4.6.0.2) line icon of a condition: clear and partly have a night variant; with [color] (the
 * home's «Цветные значения») the multicolour one, else the white one the face tints. THUNDER_HAIL, newer than
 * those icons, takes the thunder one.
 */
@DrawableRes
internal fun wxClassicIconRes(c: WeatherCond, day: Boolean, color: Boolean): Int =
    if (color) wxClassicColorRes(c, day) else wxClassicMonoRes(c, day)

@DrawableRes
private fun wxClassicMonoRes(c: WeatherCond, day: Boolean): Int = when (c) {
    WeatherCond.CLEAR -> if (day) R.drawable.bricks_wx_clear_day else R.drawable.bricks_wx_clear_night
    WeatherCond.PARTLY -> if (day) R.drawable.bricks_wx_partly_day else R.drawable.bricks_wx_partly_night
    WeatherCond.CLOUDY -> R.drawable.bricks_wx_cloudy
    WeatherCond.FOG -> R.drawable.bricks_wx_fog
    WeatherCond.DRIZZLE -> R.drawable.bricks_wx_drizzle
    WeatherCond.RAIN -> R.drawable.bricks_wx_rain
    WeatherCond.SHOWERS -> R.drawable.bricks_wx_showers
    WeatherCond.SLEET -> R.drawable.bricks_wx_sleet
    WeatherCond.SNOW -> R.drawable.bricks_wx_snow
    WeatherCond.THUNDER, WeatherCond.THUNDER_HAIL -> R.drawable.bricks_wx_thunder
    WeatherCond.UNKNOWN -> R.drawable.bricks_wx_unknown
}

@DrawableRes
private fun wxClassicColorRes(c: WeatherCond, day: Boolean): Int = when (c) {
    WeatherCond.CLEAR -> if (day) R.drawable.bricks_wx_clear_day_color else R.drawable.bricks_wx_clear_night_color
    WeatherCond.PARTLY -> if (day) R.drawable.bricks_wx_partly_day_color else R.drawable.bricks_wx_partly_night_color
    WeatherCond.CLOUDY -> R.drawable.bricks_wx_cloudy_color
    WeatherCond.FOG -> R.drawable.bricks_wx_fog_color
    WeatherCond.DRIZZLE -> R.drawable.bricks_wx_drizzle_color
    WeatherCond.RAIN -> R.drawable.bricks_wx_rain_color
    WeatherCond.SHOWERS -> R.drawable.bricks_wx_showers_color
    WeatherCond.SLEET -> R.drawable.bricks_wx_sleet_color
    WeatherCond.SNOW -> R.drawable.bricks_wx_snow_color
    WeatherCond.THUNDER, WeatherCond.THUNDER_HAIL -> R.drawable.bricks_wx_thunder_color
    WeatherCond.UNKNOWN -> R.drawable.bricks_wx_unknown_color
}
