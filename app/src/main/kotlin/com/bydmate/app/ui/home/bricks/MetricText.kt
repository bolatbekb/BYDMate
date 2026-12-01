@file:Suppress("TooManyFunctions") // small pure text/format helpers kept together

package com.bydmate.app.ui.home.bricks

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.bydmate.app.R
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.MetricDef
import com.bydmate.bricks.MetricGroup
import com.bydmate.bricks.MetricValue
import java.util.Locale

/** What a brick writes for a value it has not got. */
internal const val DASH = "—"

/** 1×1 bricks: the icon's share of the height; the value takes the rest. */
internal const val TINY_ICON_SHARE = 0.4f

/** One-line (2×1, 3×1) bricks: the label's width weight against a value's 1. */
internal const val ROW_LABEL_WEIGHT = 0.8f

@StringRes
@Suppress("CyclomaticComplexMethod") // a flat key to string-resource table
fun metricLabelRes(key: String): Int = when (key) {
    "bat.soc" -> R.string.bricks_label_bat_soc
    "bat.power" -> R.string.bricks_label_bat_power
    "bat.temp" -> R.string.bricks_label_bat_temp
    "bat.remain" -> R.string.bricks_label_bat_remain
    "bat.soh" -> R.string.bricks_label_bat_soh
    "bat.cellDelta" -> R.string.bricks_label_bat_cellDelta
    "bat.voltage" -> R.string.bricks_label_bat_voltage
    "bat.current" -> R.string.bricks_label_bat_current
    "bat.insulation" -> R.string.bricks_label_bat_insulation
    "bat.maxCharge" -> R.string.bricks_label_bat_maxCharge
    "bat.maxDischarge" -> R.string.bricks_label_bat_maxDischarge
    "climate.inside" -> R.string.bricks_label_climate_inside
    "climate.outside" -> R.string.bricks_label_climate_outside
    "climate.set" -> R.string.bricks_label_climate_set
    "climate.ac" -> R.string.bricks_label_climate_ac
    "climate.auto" -> R.string.bricks_label_climate_auto
    "climate.fan" -> R.string.bricks_label_climate_fan
    "climate.recirc" -> R.string.bricks_label_climate_recirc
    "climate.defrost" -> R.string.bricks_label_climate_defrost
    "climate.compressor" -> R.string.bricks_label_climate_compressor
    "trip.km" -> R.string.bricks_label_trip_km
    "trip.kwh" -> R.string.bricks_label_trip_kwh
    "trip.consumption" -> R.string.bricks_label_trip_consumption
    "trip.duration" -> R.string.bricks_label_trip_duration
    "trip.avgSpeed" -> R.string.bricks_label_trip_avgSpeed
    "drive.speed" -> R.string.bricks_label_drive_speed
    "phev.fuel" -> R.string.bricks_label_phev_fuel
    "phev.mode" -> R.string.bricks_label_phev_mode
    "phev.rpm" -> R.string.bricks_label_phev_rpm
    "phev.fuelRange" -> R.string.bricks_label_phev_fuelRange
    "phev.fuelTotal" -> R.string.bricks_label_phev_fuelTotal
    "phev.kmEv" -> R.string.bricks_label_phev_kmEv
    "phev.kmHev" -> R.string.bricks_label_phev_kmHev
    "phev.evShare" -> R.string.bricks_label_phev_evShare
    else -> R.string.bricks_label_unknown
}

@StringRes
fun brickTitleRes(typeId: String): Int = when (typeId) {
    BrickTypes.BATTERY -> R.string.bricks_title_battery
    BrickTypes.CLIMATE -> R.string.bricks_title_climate
    BrickTypes.TRIP -> R.string.bricks_title_trip
    BrickTypes.PHEV -> R.string.bricks_title_phev
    BrickTypes.SINGLE -> R.string.bricks_title_single
    BrickTypes.PLAYER -> R.string.bricks_title_player
    BrickTypes.BUTTONS -> R.string.bricks_title_buttons
    BrickTypes.CLOCK -> R.string.bricks_title_clock
    BrickTypes.WEATHER -> R.string.bricks_title_weather
    else -> R.string.bricks_label_unknown
}

/**
 * Ruling 11: the line icon of a 1×1 brick. A group by its type, a single by its metric's group; anything
 * else (a single without a metric) gets the gauge.
 */
@DrawableRes
@Suppress("CyclomaticComplexMethod") // a flat group to icon table
internal fun brickIconRes(typeId: String, metric: MetricDef?): Int = when (typeId) {
    BrickTypes.BATTERY -> R.drawable.gr_ic_battery
    BrickTypes.CLIMATE -> R.drawable.gr_ic_therm
    BrickTypes.TRIP -> R.drawable.gr_ic_route
    BrickTypes.PHEV -> R.drawable.gr_ic_fuel
    else -> when (metric?.group) {
        MetricGroup.BATTERY -> R.drawable.gr_ic_battery
        MetricGroup.RANGE, MetricGroup.TRIP -> R.drawable.gr_ic_route
        MetricGroup.PHEV -> R.drawable.gr_ic_fuel
        MetricGroup.CLIMATE -> R.drawable.gr_ic_therm
        MetricGroup.DRIVE -> R.drawable.gr_ic_speed
        MetricGroup.TYRES -> R.drawable.gr_ic_wheel
        MetricGroup.BODY -> R.drawable.gr_ic_car
        MetricGroup.CABIN -> R.drawable.gr_ic_seat
        MetricGroup.PERIOD -> R.drawable.gr_ic_clock
        MetricGroup.HEALTH -> R.drawable.gr_ic_heart
        MetricGroup.CHARGING -> R.drawable.gr_ic_plug
        null -> R.drawable.gr_ic_gauge
    }
}

/** Names the lookup of [formatMetric] understands: unit_* and state_*. */
internal val METRIC_STRING_NAMES = listOf(
    "unit_pct", "unit_kw", "unit_kwh", "unit_deg", "unit_mv", "unit_v", "unit_a", "unit_kohm",
    "unit_km", "unit_kmh", "unit_min", "unit_l", "unit_rpm", "unit_kwh100",
    "state_on", "state_off", "state_auto", "state_ev", "state_hev",
)

@Suppress("CyclomaticComplexMethod") // a flat name to string-resource table
private fun resFor(name: String): Int = when (name) {
    "unit_pct" -> R.string.bricks_unit_pct
    "unit_kw" -> R.string.bricks_unit_kw
    "unit_kwh" -> R.string.bricks_unit_kwh
    "unit_deg" -> R.string.bricks_unit_deg
    "unit_mv" -> R.string.bricks_unit_mv
    "unit_v" -> R.string.bricks_unit_v
    "unit_a" -> R.string.bricks_unit_a
    "unit_kohm" -> R.string.bricks_unit_kohm
    "unit_km" -> R.string.bricks_unit_km
    "unit_kmh" -> R.string.bricks_unit_kmh
    "unit_min" -> R.string.bricks_unit_min
    "unit_l" -> R.string.bricks_unit_l
    "unit_rpm" -> R.string.bricks_unit_rpm
    "unit_kwh100" -> R.string.bricks_unit_kwh100
    "state_on" -> R.string.bricks_state_on
    "state_off" -> R.string.bricks_state_off
    "state_auto" -> R.string.bricks_state_auto
    "state_ev" -> R.string.bricks_state_ev
    else -> R.string.bricks_state_hev
}

/** Unit and decimals per key; a key without a unit prints the bare number. */
private data class Fmt(val unit: String?, val decimals: Int)

@Suppress("CyclomaticComplexMethod") // a flat key to unit table
private fun fmtOf(key: String): Fmt = when (key) {
    "bat.soc", "bat.soh", "phev.fuel", "phev.evShare" -> Fmt("unit_pct", if (key == "bat.soh") 1 else 0)
    "bat.power", "bat.maxCharge", "bat.maxDischarge", "climate.compressor" -> Fmt("unit_kw", 1)
    "bat.remain", "trip.kwh" -> Fmt("unit_kwh", 1)
    "bat.temp", "climate.inside", "climate.outside", "climate.set" -> Fmt("unit_deg", 0)
    "bat.cellDelta" -> Fmt("unit_mv", 0)
    "bat.voltage" -> Fmt("unit_v", 0)
    "bat.current" -> Fmt("unit_a", 1)
    "bat.insulation" -> Fmt("unit_kohm", 0)
    "trip.km", "phev.fuelRange", "phev.kmEv", "phev.kmHev" -> Fmt("unit_km", 0)
    "trip.consumption" -> Fmt("unit_kwh100", 1)
    "trip.duration" -> Fmt("unit_min", 0)
    "trip.avgSpeed", "drive.speed" -> Fmt("unit_kmh", 0)
    "phev.fuelTotal" -> Fmt("unit_l", 1)
    "phev.rpm" -> Fmt("unit_rpm", 0)
    else -> Fmt(null, 0)
}

private fun formatCode(code: Int, str: (String) -> String): String = when (code) {
    1, 2 -> str("state_ev")
    3 -> str("state_hev")
    else -> DASH
}

private fun formatFlag(key: String, on: Boolean, str: (String) -> String): String = when {
    key == "climate.auto" && on -> str("state_auto")
    on -> str("state_on")
    else -> str("state_off")
}

private fun formatSpan(v: MetricValue.Span, deg: String, number: (Double) -> String): String {
    val mn = v.min
    val mx = v.max
    val single = v.avg ?: mn ?: mx
    return when {
        mn != null && mx != null -> number(mn) + "…" + number(mx) + deg
        single != null -> number(single) + deg
        else -> DASH
    }
}

/**
 * Pure text of one value; [str] resolves a name from [METRIC_STRING_NAMES].
 * Percent and degree stick to the number, other units follow after a space.
 */
internal fun formatMetric(
    key: String,
    v: MetricValue?,
    str: (String) -> String,
    locale: Locale = Locale.getDefault(),
): String {
    if (v == null) return DASH
    val f = fmtOf(key)
    fun number(x: Double) = String.format(locale, "%.${f.decimals}f", x)
    fun withUnit(s: String): String = when (f.unit) {
        null -> s
        "unit_pct", "unit_deg" -> s + str(f.unit)
        else -> s + " " + str(f.unit)
    }
    return when (v) {
        is MetricValue.Num -> withUnit(number(v.v))
        is MetricValue.Code -> formatCode(v.v, str)
        is MetricValue.Flag -> formatFlag(key, v.on, str)
        is MetricValue.Span -> {
            formatSpan(v, f.unit?.let(str) ?: "", ::number)
        }
        is MetricValue.Multi -> DASH // Task 3 replaces this
        is MetricValue.Money -> withUnit(number(v.v)) + " " + v.currency // Task 3 replaces this
    }
}

@Composable
fun metricText(key: String, v: MetricValue?): String {
    if (v == null) return DASH
    val strings = METRIC_STRING_NAMES.associateWith { stringResource(resFor(it)) }
    return formatMetric(key, v, { strings.getValue(it) })
}

/**
 * A number of [key] as [metricText] writes it (its unit and decimals, the device locale), as a plain
 * function for a draw phase: the strings are resolved here, in composition.
 */
@Composable
internal fun rememberNumberText(key: String): (Double) -> String {
    val strings = METRIC_STRING_NAMES.map { stringResource(resFor(it)) }
    return remember(key, strings) {
        val byName = METRIC_STRING_NAMES.zip(strings).toMap()
        val fmt: (Double) -> String = { x -> formatMetric(key, MetricValue.Num(x), { byName.getValue(it) }) }
        fmt
    }
}
