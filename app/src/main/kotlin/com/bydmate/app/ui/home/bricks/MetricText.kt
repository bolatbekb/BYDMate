@file:Suppress("TooManyFunctions") // small pure text/format helpers kept together

package com.bydmate.app.ui.home.bricks

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.bydmate.app.R
import com.bydmate.bricks.APPROX_MARK
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.MetricDef
import com.bydmate.bricks.MetricGroup
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.MultiSummary
import com.bydmate.bricks.multiSummary
import java.util.Locale
import kotlin.math.abs

/** What a brick writes for a value it has not got. */
internal const val DASH = "—"

/** 1×1 bricks: the icon's share of the height; the value takes the rest. */
internal const val TINY_ICON_SHARE = 0.4f

/** One-line (2×1, 3×1) bricks: the label's width weight against a value's 1. */
internal const val ROW_LABEL_WEIGHT = 0.8f

@StringRes
@Suppress("CyclomaticComplexMethod", "LongMethod") // a flat key to string-resource table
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
    "trip.fuel" -> R.string.bricks_label_trip_fuel
    "trip.duration" -> R.string.bricks_label_trip_duration
    "trip.avgSpeed" -> R.string.bricks_label_trip_avgSpeed
    "drive.speed" -> R.string.bricks_label_drive_speed
    "phev.fuel" -> R.string.bricks_label_phev_fuel
    "phev.fuelLitres" -> R.string.bricks_label_phev_fuelLitres
    "phev.fuelToFull" -> R.string.bricks_label_phev_fuelToFull
    "phev.mode" -> R.string.bricks_label_phev_mode
    "phev.rpm" -> R.string.bricks_label_phev_rpm
    "phev.fuelRange" -> R.string.bricks_label_phev_fuelRange
    "phev.fuelTotal" -> R.string.bricks_label_phev_fuelTotal
    "phev.kmEv" -> R.string.bricks_label_phev_kmEv
    "phev.kmHev" -> R.string.bricks_label_phev_kmHev
    "phev.evShare" -> R.string.bricks_label_phev_evShare
    "bat.diagSpread" -> R.string.bricks_label_bat_diagSpread
    "bat.diagProbes" -> R.string.bricks_label_bat_diagProbes
    "range.real" -> R.string.bricks_label_range_real
    "range.car" -> R.string.bricks_label_range_car
    "range.consumption" -> R.string.bricks_label_range_consumption
    "range.fuel" -> R.string.bricks_label_range_fuel
    "range.total" -> R.string.bricks_label_range_total
    "climate.seatHeatD" -> R.string.bricks_label_climate_seatHeatD
    "climate.seatHeatP" -> R.string.bricks_label_climate_seatHeatP
    "climate.seatVentD" -> R.string.bricks_label_climate_seatVentD
    "climate.seatVentP" -> R.string.bricks_label_climate_seatVentP
    "trip.cost" -> R.string.bricks_label_trip_cost
    "drive.gear" -> R.string.bricks_label_drive_gear
    "drive.mode" -> R.string.bricks_label_drive_mode
    "drive.power" -> R.string.bricks_label_drive_power
    "drive.split" -> R.string.bricks_label_drive_split
    "drive.rpmFront" -> R.string.bricks_label_drive_rpmFront
    "drive.rpmRear" -> R.string.bricks_label_drive_rpmRear
    "drive.motorTempF" -> R.string.bricks_label_drive_motorTempF
    "drive.motorTempR" -> R.string.bricks_label_drive_motorTempR
    "drive.invTempF" -> R.string.bricks_label_drive_invTempF
    "drive.invTempR" -> R.string.bricks_label_drive_invTempR
    "drive.accel" -> R.string.bricks_label_drive_accel
    "drive.brake" -> R.string.bricks_label_drive_brake
    "tyre.pressure" -> R.string.bricks_label_tyre_pressure
    "tyre.temp" -> R.string.bricks_label_tyre_temp
    "body.lock" -> R.string.bricks_label_body_lock
    "body.doors" -> R.string.bricks_label_body_doors
    "body.trunk" -> R.string.bricks_label_body_trunk
    "body.frunk" -> R.string.bricks_label_body_frunk
    "body.windows" -> R.string.bricks_label_body_windows
    "body.sunroof" -> R.string.bricks_label_body_sunroof
    "body.hood" -> R.string.bricks_label_body_hood
    "cabin.belts" -> R.string.bricks_label_cabin_belts
    "cabin.seats" -> R.string.bricks_label_cabin_seats
    "cabin.lowBeam" -> R.string.bricks_label_cabin_lowBeam
    "cabin.highBeam" -> R.string.bricks_label_cabin_highBeam
    "cabin.drl" -> R.string.bricks_label_cabin_drl
    "cabin.wipers" -> R.string.bricks_label_cabin_wipers
    "period.todayKm" -> R.string.bricks_label_period_todayKm
    "period.cost" -> R.string.bricks_label_period_cost
    "period.km" -> R.string.bricks_label_period_km
    "period.kwh100" -> R.string.bricks_label_period_kwh100
    "period.fuel" -> R.string.bricks_label_period_fuel
    "period.trips" -> R.string.bricks_label_period_trips
    "health.v12" -> R.string.bricks_label_health_v12
    "health.errors" -> R.string.bricks_label_health_errors
    "health.keyBattery" -> R.string.bricks_label_health_keyBattery
    "health.alerts" -> R.string.bricks_label_health_alerts
    "charge.power" -> R.string.bricks_label_charge_power
    "charge.soc" -> R.string.bricks_label_charge_soc
    "charge.gained" -> R.string.bricks_label_charge_gained
    "charge.duration" -> R.string.bricks_label_charge_duration
    "charge.cost" -> R.string.bricks_label_charge_cost
    "phev.coolant" -> R.string.bricks_label_phev_coolant
    "phev.fuelTrip" -> R.string.bricks_label_phev_fuelTrip
    "phev.fuelWeek" -> R.string.bricks_label_phev_fuelWeek
    "bat.toFull" -> R.string.bricks_label_bat_toFull
    "range.realEv" -> R.string.bricks_label_range_real_ev
    "range.realFuel" -> R.string.bricks_label_range_real_fuel
    "range.batPct" -> R.string.bricks_label_range_bat_pct
    "range.batKwh" -> R.string.bricks_label_range_bat_kwh
    "range.fuelPct" -> R.string.bricks_label_range_fuel_pct
    "range.fuelL" -> R.string.bricks_label_range_fuel_l
    "range.batToFull" -> R.string.bricks_label_range_bat_tofull
    "range.fuelToFull" -> R.string.bricks_label_range_fuel_tofull
    else -> R.string.bricks_label_unknown
}

@StringRes
@Suppress("CyclomaticComplexMethod") // a flat type to string-resource table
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
    BrickTypes.RANGE -> R.string.bricks_title_range
    BrickTypes.CHARGING -> R.string.bricks_title_charging
    BrickTypes.DRIVE -> R.string.bricks_title_drive
    BrickTypes.TYRES -> R.string.bricks_title_tyres
    BrickTypes.BODY -> R.string.bricks_title_body
    BrickTypes.CABIN -> R.string.bricks_title_cabin
    BrickTypes.HEALTH -> R.string.bricks_title_health
    BrickTypes.PERIOD -> R.string.bricks_title_period
    BrickTypes.NAVIGATOR -> R.string.bricks_title_navigator
    BrickTypes.PHOTOS -> R.string.bricks_title_photos
    BrickTypes.SPEEDO -> R.string.bricks_title_speedo
    BrickTypes.ENGINE -> R.string.bricks_title_engine
    BrickTypes.MOTORS -> R.string.bricks_title_motors
    BrickTypes.MESSAGES -> R.string.bricks_title_messages
    BrickTypes.CLIMATE_KEYS -> R.string.bricks_title_climate_keys
    BrickTypes.CLUSTER -> R.string.bricks_title_cluster
    BrickTypes.TWO_ENERGIES -> R.string.bricks_title_two_energies
    BrickTypes.GRAPHITE -> R.string.bricks_title_graphite
    BrickTypes.NAV_MAP -> R.string.bricks_title_navmap
    BrickTypes.DISUS -> R.string.bricks_title_disus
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
    BrickTypes.RANGE -> R.drawable.gr_ic_gauge
    BrickTypes.CHARGING -> R.drawable.gr_ic_plug
    BrickTypes.DRIVE, BrickTypes.SPEEDO, BrickTypes.MOTORS -> R.drawable.gr_ic_speed
    BrickTypes.ENGINE -> R.drawable.gr_ic_fuel
    BrickTypes.TYRES -> R.drawable.gr_ic_wheel
    BrickTypes.BODY, BrickTypes.PHOTOS -> R.drawable.gr_ic_car
    BrickTypes.CABIN -> R.drawable.gr_ic_seat
    BrickTypes.HEALTH, BrickTypes.MESSAGES -> R.drawable.gr_ic_heart
    BrickTypes.CLIMATE_KEYS -> R.drawable.gr_ic_seat
    BrickTypes.PERIOD -> R.drawable.gr_ic_clock
    BrickTypes.NAVIGATOR -> R.drawable.gr_ic_route
    BrickTypes.DISUS -> R.drawable.gr_ic_car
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

/** Names the lookup of [formatMetric] understands: unit_*, gear_*, mode_*, state_* and multi_*. */
internal val METRIC_STRING_NAMES = listOf(
    "unit_pct", "unit_kw", "unit_kwh", "unit_deg", "unit_mv", "unit_v", "unit_a", "unit_kohm",
    "unit_km", "unit_kmh", "unit_min", "unit_l", "unit_rpm", "unit_kwh100", "unit_bar", "unit_psi", "unit_m",
    "gear_p", "gear_r", "gear_n", "gear_d", "mode_eco", "mode_sport", "mode_normal", "mode_snow",
    "state_on", "state_off", "state_auto", "state_ev", "state_hev",
    "state_locked", "state_unlocked", "state_open", "state_closed", "state_low", "state_ok",
    "multi_closed", "multi_open", "multi_buckled", "multi_unbuckled", "multi_occupied", "unit_l100",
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
    "state_hev" -> R.string.bricks_state_hev
    else -> resFor3b(name)
}

/** The names plan 3b adds; an unknown name is the dash. */
@Suppress("CyclomaticComplexMethod") // a flat name to string-resource table
private fun resFor3b(name: String): Int = when (name) {
    "unit_bar" -> R.string.bricks_unit_bar
    "unit_psi" -> R.string.bricks_unit_psi
    "unit_m" -> R.string.bricks_unit_m
    "unit_l100" -> R.string.bricks_unit_l100
    "gear_p" -> R.string.bricks_gear_p
    "gear_r" -> R.string.bricks_gear_r
    "gear_n" -> R.string.bricks_gear_n
    "gear_d" -> R.string.bricks_gear_d
    "mode_eco" -> R.string.bricks_mode_eco
    "mode_sport" -> R.string.bricks_mode_sport
    "mode_normal" -> R.string.bricks_mode_normal
    "mode_snow" -> R.string.bricks_mode_snow
    "state_locked" -> R.string.bricks_state_locked
    "state_unlocked" -> R.string.bricks_state_unlocked
    "state_open" -> R.string.bricks_state_open
    "state_closed" -> R.string.bricks_state_closed
    "state_low" -> R.string.bricks_state_low
    "state_ok" -> R.string.bricks_state_ok
    "multi_closed" -> R.string.bricks_multi_closed
    "multi_open" -> R.string.bricks_multi_open
    "multi_buckled" -> R.string.bricks_multi_buckled
    "multi_unbuckled" -> R.string.bricks_multi_unbuckled
    "multi_occupied" -> R.string.bricks_multi_occupied
    else -> R.string.bricks_label_unknown
}

/** Unit and decimals per key; a key without a unit prints the bare number. */
private data class Fmt(val unit: String?, val decimals: Int)

@Suppress("CyclomaticComplexMethod") // a flat key to unit table
private fun fmtOf(key: String): Fmt = when (key) {
    "bat.soc", "bat.soh", "phev.fuel", "phev.evShare" -> Fmt("unit_pct", if (key == "bat.soh") 1 else 0)
    "bat.power", "bat.maxCharge", "bat.maxDischarge", "climate.compressor" -> Fmt("unit_kw", 1)
    "bat.remain", "bat.toFull", "trip.kwh" -> Fmt("unit_kwh", 1)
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
    "phev.fuelLitres", "phev.fuelToFull" -> Fmt("unit_l", 0)
    "phev.rpm" -> Fmt("unit_rpm", 0)
    else -> fmtOf3b(key)
}

/** Units of the plan 3b keys; seats, trips, errors and alerts print the bare number. */
@Suppress("CyclomaticComplexMethod") // a flat key to unit table
private fun fmtOf3b(key: String): Fmt = when {
    key in setOf("range.real", "range.realEv", "range.realFuel", "range.car", "range.fuel", "range.total", "period.km") -> Fmt("unit_km", 0)
    key == "range.batPct" || key == "range.fuelPct" -> Fmt("unit_pct", 0)
    key == "range.batKwh" || key == "range.batToFull" -> Fmt("unit_kwh", 1)
    key == "range.fuelL" || key == "range.fuelToFull" -> Fmt("unit_l", 0)
    key == "period.todayKm" -> Fmt("unit_km", 1)
    key == "range.consumption" || key == "period.kwh100" -> Fmt("unit_kwh100", 1)
    key == "drive.power" || key == "charge.power" -> Fmt("unit_kw", 1)
    key in setOf("drive.split", "drive.accel", "drive.brake", "body.sunroof", "charge.soc") -> Fmt("unit_pct", 0)
    key.startsWith("drive.rpm") -> Fmt("unit_rpm", 0)
    key.startsWith("drive.motorTemp") || key.startsWith("drive.invTemp") -> Fmt("unit_deg", 0)
    key == "tyre.temp" || key == "bat.diagProbes" || key == "phev.coolant" -> Fmt("unit_deg", 0)
    key in setOf("phev.fuelTrip", "phev.fuelWeek", "trip.fuel", "period.fuel") -> Fmt("unit_l100", 1)
    key == "bat.diagSpread" -> Fmt("unit_mv", 0)
    key == "health.v12" -> Fmt("unit_v", 1)
    key == "charge.gained" -> Fmt("unit_kwh", 1)
    key == "charge.duration" -> Fmt("unit_min", 0)
    else -> Fmt(null, 0)
}

private val GEARS = listOf("gear_p", "gear_r", "gear_n", "gear_d")
private val DRIVE_MODES = listOf("mode_eco", "mode_sport", "mode_normal", "mode_snow")

private fun formatCode(key: String, code: Int, str: (String) -> String): String = when (key) {
    "drive.gear" -> GEARS.getOrNull(code - 1)?.let(str) ?: DASH
    "drive.mode" -> DRIVE_MODES.getOrNull(code - 1)?.let(str) ?: DASH
    else -> when (code) {
        1, 2 -> str("state_ev")
        3 -> str("state_hev")
        else -> DASH
    }
}

private fun formatFlag(key: String, on: Boolean, str: (String) -> String): String = when (key) {
    "body.lock" -> str(if (on) "state_locked" else "state_unlocked")
    "body.trunk", "body.frunk", "body.hood" -> str(if (on) "state_open" else "state_closed")
    "health.keyBattery" -> str(if (on) "state_low" else "state_ok")
    "climate.auto" -> str(if (on) "state_auto" else "state_off")
    else -> str(if (on) "state_on" else "state_off")
}

/** kPa to bar; to psi. */
private const val KPA_PER_BAR = 100.0
private const val PSI_PER_KPA = 0.1450377

/** «a…b» with the unit, or one value when both ends print the same. */
private fun rangeText(min: String, max: String, unit: String, spaced: Boolean): String =
    (if (min == max) min else "$min…$max") + (if (spaced) " " else "") + unit

private fun formatMulti(
    key: String,
    v: MetricValue.Multi,
    str: (String) -> String,
    locale: Locale,
    psi: Boolean,
): String = when (val sum = multiSummary(key, v)) {
    null -> DASH
    is MultiSummary.Range -> if (key == "tyre.pressure") {
        val (scale, fmt, unit) =
            if (psi) Triple(PSI_PER_KPA, "%.0f", "unit_psi") else Triple(1 / KPA_PER_BAR, "%.1f", "unit_bar")
        rangeText(
            String.format(locale, fmt, sum.min * scale), String.format(locale, fmt, sum.max * scale), str(unit), true,
        )
    } else {
        val deg = str("unit_deg")
        rangeText(String.format(locale, "%.0f", sum.min), String.format(locale, "%.0f", sum.max), deg, false)
    }
    is MultiSummary.Count -> when (key) {
        "cabin.belts" -> if (sum.n == 0) str("multi_buckled") else String.format(locale, str("multi_unbuckled"), sum.n)
        "cabin.seats" -> String.format(locale, str("multi_occupied"), sum.n)
        else -> if (sum.n == 0) str("multi_closed") else String.format(locale, str("multi_open"), sum.n)
    }
}

/** Ruling 6: two decimals below 100, else none; the currency follows after a space. */
private const val MONEY_CENTS_BELOW = 100.0

private fun formatMoney(v: MetricValue.Money, locale: Locale): String =
    String.format(locale, if (abs(v.v) < MONEY_CENTS_BELOW) "%.2f %s" else "%.0f %s", v.v, v.currency)

/** A sum of money as the bricks write it (Ruling 6), for lines that are not a metric (the period's trips). */
internal fun moneyText(v: Double, currency: String, locale: Locale = Locale.getDefault()): String =
    formatMoney(MetricValue.Money(v, currency), locale).trimEnd()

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

/** «≈» before an estimate (the tank litres while the curve is not confident). */
private fun approxMark(v: MetricValue.Num): String = if (v.approx) APPROX_MARK else ""

/**
 * Pure text of one value; [str] resolves a name from [METRIC_STRING_NAMES].
 * Percent and degree stick to the number, other units follow after a space.
 */
internal fun formatMetric(
    key: String,
    v: MetricValue?,
    str: (String) -> String,
    locale: Locale = Locale.getDefault(),
    psi: Boolean = false,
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
        is MetricValue.Num -> approxMark(v) + withUnit(number(v.v))
        is MetricValue.Code -> formatCode(key, v.v, str)
        is MetricValue.Flag -> formatFlag(key, v.on, str)
        is MetricValue.Span -> {
            formatSpan(v, f.unit?.let(str) ?: "", ::number)
        }
        is MetricValue.Multi -> formatMulti(key, v, str, locale, psi)
        is MetricValue.Money -> formatMoney(v, locale)
    }
}

/** Tyre pressure in psi instead of bar (the app setting), provided by the bricks home. */
internal val LocalBricksPsi: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** The [METRIC_STRING_NAMES] strings, resolved once per configuration (a language switch rebuilds them). */
@Composable
private fun rememberMetricStrings(): Map<String, String> {
    val conf = LocalConfiguration.current
    val ctx = LocalContext.current
    return remember(conf, ctx) { METRIC_STRING_NAMES.associateWith { ctx.getString(resFor(it)) } }
}

@Composable
fun metricText(key: String, v: MetricValue?): String {
    val strings = rememberMetricStrings()
    val psi = LocalBricksPsi.current
    if (v == null) return DASH
    return formatMetric(key, v, { strings.getValue(it) }, psi = psi)
}

/**
 * One wheel's pressure with a chosen number of decimals — the «Сетка» tile wants two on all sizes but
 * the 1×1 (where the bare number has to stay short). Honours the bar/psi unit setting. fork-local.
 */
@Composable
internal fun tyrePressureText(kpa: Double?, decimals: Int): String {
    if (kpa == null) return DASH
    val strings = rememberMetricStrings()
    val locale = Locale.getDefault()
    return if (LocalBricksPsi.current) {
        String.format(locale, "%.0f", kpa * PSI_PER_KPA) + " " + strings.getValue("unit_psi")
    } else {
        String.format(locale, "%.${decimals}f", kpa / KPA_PER_BAR) + " " + strings.getValue("unit_bar")
    }
}

/**
 * A number of [key] as [metricText] writes it (its unit and decimals, the device locale), as a plain
 * function for a draw phase: the strings are resolved here, in composition.
 */
@Composable
internal fun rememberNumberText(key: String): (Double) -> String {
    val strings = rememberMetricStrings()
    return remember(key, strings) {
        val fmt: (Double) -> String = { x -> formatMetric(key, MetricValue.Num(x), { strings.getValue(it) }) }
        fmt
    }
}
