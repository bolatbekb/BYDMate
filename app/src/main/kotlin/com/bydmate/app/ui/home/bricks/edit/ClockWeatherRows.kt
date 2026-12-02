package com.bydmate.app.ui.home.bricks.edit

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.weather.BricksWeatherEntryPoint
import com.bydmate.app.fork.bricks.weather.WeatherPlaces
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.home.bricks.clockStyleRes
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.ClockStyle
import com.bydmate.bricks.WeatherCity
import com.bydmate.bricks.WeatherExtra
import com.bydmate.bricks.WeatherIcons
import com.bydmate.bricks.validPlace
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** «Стиль» of a «Дата и время» brick: one item, the styles as chips. */
internal fun LazyListScope.clockItems(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    item(key = "clockStyle") { ClockStyleRow(instance, onChange) }
}

/** The clock's styles (ruling 14) as keys; the chosen one is in the accent. Writes `extra["style"]`. */
@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun ClockStyleRow(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    val s = instance.settings
    val chosen = ClockStyle.of(s.extra)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.bricks_set_clock_style))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (style in ClockStyle.entries) {
                EditTextKey(stringResource(clockStyleRes(style)), accent = style == chosen) {
                    onChange(s.copy(extra = s.extra + (ClockStyle.EXTRA_KEY to style.id)))
                }
            }
        }
    }
}

/**
 * The settings of a «Погода» brick (Open-Meteo only, no keys): the city for when there is no GPS
 * («Найти» geocodes it), where the brick takes its weather from now, the network note and the icons.
 */
internal fun LazyListScope.weatherItems(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    item(key = "weatherCity") { WeatherCityRow(instance, onChange) }
    item(key = "weatherPlace") { WeatherPlaceLine(instance) }
    item(key = "weatherNote") { RowNote(stringResource(R.string.bricks_weather_net_note)) }
    item(key = "weatherIcons") { WeatherIconsRow(instance, onChange) }
}

/** «Иконки»: «Анимированные» (the default) or «Классические»; the chosen one is in the accent. Writes `extra["icons"]`. */
@Composable
private fun WeatherIconsRow(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    val s = instance.settings
    val chosen = WeatherExtra.read(s.extra).icons
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.bricks_set_weather_icons))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (icons in WeatherIcons.entries) {
                EditTextKey(stringResource(weatherIconsRes(icons)), accent = icons == chosen) {
                    onChange(s.copy(extra = WeatherExtra.withIcons(s.extra, icons)))
                }
            }
        }
    }
}

@StringRes
private fun weatherIconsRes(icons: WeatherIcons): Int = when (icons) {
    WeatherIcons.ANIMATED -> R.string.bricks_set_weather_icons_animated
    WeatherIcons.CLASSIC -> R.string.bricks_set_weather_icons_classic
}

/** What the last «Найти» answered. */
private sealed interface FindResult {
    data class Found(val name: String) : FindResult
    data object NotFound : FindResult
    data object Offline : FindResult
}

/** «Город (если нет GPS)» of a brick: [WeatherCityEditor] writing the brick's `extra`. */
@Composable
private fun WeatherCityRow(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    val latest by rememberUpdatedState(instance)
    val change by rememberUpdatedState(onChange)
    key(instance.id) {
        WeatherCityEditor(WeatherExtra.read(instance.settings.extra).city) { c ->
            val s = latest.settings
            change(s.copy(extra = WeatherExtra.withCity(s.extra, c)))
        }
    }
}

/**
 * «Город (если нет GPS)»: a field, «Очистить» while a city is set, and «Найти». Only the key asks the
 * network (geocoding through [WeatherPlaces]); typing never does. A found city goes to [onCity] at once,
 * «Очистить» sends null. Shared by the «Погода» brick and the Graphite weather card.
 */
@Composable
internal fun WeatherCityEditor(city: WeatherCity?, onCity: (WeatherCity?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // The app language (per-app locale) for city names.
    val language = LocalConfiguration.current.locales[0].toLanguageTag()
    val send by rememberUpdatedState(onCity)
    var text by rememberSaveable { mutableStateOf(city?.name.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<FindResult?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(stringResource(R.string.bricks_set_weather_city))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SkinField(text, Modifier.weight(1f), error = result == FindResult.NotFound) {
                text = it.take(CITY_MAX)
                result = null
            }
            if (city != null) {
                EditTextKey(stringResource(R.string.bricks_weather_clear)) {
                    send(null)
                    text = ""
                    result = null
                }
            }
            EditTextKey(stringResource(R.string.bricks_weather_find), accent = true, enabled = !busy && text.isNotBlank()) {
                busy = true
                scope.launch {
                    val http = EntryPointAccessors.fromApplication(context.applicationContext, BricksWeatherEntryPoint::class.java)
                        .http()
                    val found = WeatherPlaces(http).find(text, language)
                    busy = false
                    result = found.fold(
                        onSuccess = { c ->
                            send(c)
                            text = c.name
                            FindResult.Found(c.name)
                        },
                        onFailure = { if (it is WeatherPlaces.NotFound) FindResult.NotFound else FindResult.Offline },
                    )
                }
            }
        }
        when (val r = result) {
            is FindResult.Found -> RowNote(stringResource(R.string.bricks_weather_city_found, r.name))
            FindResult.NotFound -> RowNote(stringResource(R.string.bricks_weather_city_not_found))
            FindResult.Offline -> RowNote(stringResource(R.string.bricks_weather_offline))
            null -> Unit
        }
    }
}

/** «Сейчас: по GPS машины», «Сейчас: Казань», or «Нет места: укажите город» for a brick. */
@Composable
private fun WeatherPlaceLine(instance: BrickInstance) {
    WeatherPlaceLine(WeatherExtra.read(instance.settings.extra).city)
}

/** «Сейчас: по GPS машины», «Сейчас: [city]», or «Нет места: укажите город». */
@Composable
internal fun WeatherPlaceLine(city: WeatherCity?) {
    val gps by remember { TrackingService.lastLocation.map { it != null && validPlace(it.latitude, it.longitude) }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(false)
    val text = when {
        gps -> stringResource(R.string.bricks_weather_place_gps)
        city != null -> stringResource(R.string.bricks_weather_place_city, city.name)
        else -> stringResource(R.string.bricks_weather_no_place)
    }
    RowLabel(text)
}

/** A city name is cut to this many characters. */
private const val CITY_MAX = 80
