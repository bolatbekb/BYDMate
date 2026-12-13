package com.bydmate.app.ui.home

import androidx.compose.runtime.Immutable
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.fork.metrics.MetricExtras
import com.bydmate.app.fork.metrics.MetricInputs
import com.bydmate.app.fork.metrics.MetricSources
import com.bydmate.app.fork.metrics.carRangeKm
import com.bydmate.app.fork.metrics.frontShare
import com.bydmate.app.fork.metrics.fuelRangeKm
import com.bydmate.app.fork.metrics.homeLive
import com.bydmate.app.fork.metrics.totalRangeKm
import com.bydmate.app.fork.range.RangeInputs
import com.bydmate.app.ui.dashboard.DashboardUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** A tab the retro homes draw as a key on the deck: the author's bottom-bar items minus Home. */
@Immutable
data class RetroTab(
    val route: String,
    val label: String,
    /** The same icon as the author's bottom-bar item. */
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

/** One line of the day's log on the retro screens. */
@Immutable
data class HomeEvent(val time: String, val title: String, val cost: String, val fuel: Boolean)

/**
 * Everything the retro home screens draw, already in display form. Null means the car did
 * not report it: the screens show a dash, never a made-up value.
 */
@Immutable
data class HomeData(
    val socPercent: Int?,
    val fuelPercent: Int?,
    val evRangeKm: Int?,
    val fuelRangeKm: Int?,
    val totalRangeKm: Int?,
    val insideTemp: Int?,
    val outsideTemp: Int?,
    val batteryTemp: Int?,
    val speedKmh: Int?,
    val powerKw: Double?,
    val odometerKm: Int?,
    /** "EV", "HEV" or null. */
    val driveMode: String?,
    /** Drive profile the car runs now: "ECO", "NORMAL", "SPORT", a terrain mode name, or null. */
    val driveProfile: String?,
    /** Everyday profiles this car has (ECO / NORMAL / SPORT, in that order); empty when unknown. */
    val driveProfiles: List<String>,
    /** Share of traction on the front motor, 0..1; null when unknown. */
    val frontShare: Float?,
    val periodCost: String,
    val periodKm: String,
    /** kWh/100 for each of the last seven days, oldest first; null for a day without trips. */
    val weekPer100: List<Double?>,
    val events: List<HomeEvent>,
    val currency: String,
    /** Engine speed, rpm; 0 with the engine off, null when the car does not report it. */
    val engineRpm: Int? = null,
    /** AC / heat pump compressor draw, kW. */
    val compressorKw: Double? = null,
    /** Climate on; null when unknown. */
    val acOn: Boolean? = null,
    /** Climate in AUTO; null when unknown. */
    val acAuto: Boolean? = null,
    /** Kilometres driven today (see DayMileage). */
    val todayKm: Double? = null,
    /** Gear: 1=P, 2=R, 3=N, 4=D; null when unknown. */
    val gear: Int? = null,
    /** Power state: 0=OFF, 1=ON, 2=DRIVE; null when unknown. */
    val powerState: Int? = null,
    /** Auto hold: 0=disabled, 1=standby, 2=active; null when unknown. */
    val autoPark: Int? = null,
    /** Climate set temperature, °C. */
    val acTemp: Int? = null,
    /** 0/1/2, 2 = charging now; null when unknown. */
    val chargingStatus: Int? = null,
    /** Traction battery power, kW (+ draw / − charge). */
    val batteryPowerKw: Double? = null,
    /** 12 V battery, V. */
    val voltage12v: Double? = null,
    /** HV pack to body insulation resistance, kΩ. */
    val insulationKohm: Int? = null,
    /**
     * Our honest range forecast (history-blended, never above the car's figure): the EV part, the fuel part
     * and the total. With no learned history each equals the car's own number, so a theme can show «our»
     * forecast and fall back to the car's figure, as Graphite and «Слои» do. null only when the car is silent too.
     */
    val forecastEvRangeKm: Int? = null,
    val forecastFuelRangeKm: Int? = null,
    val forecastTotalRangeKm: Int? = null,
    /** Energy held in the pack, kWh (BMS figure or soc×usable), SoH-adjusted — the one source's figure. */
    val heldKwh: Double? = null,
    /** kWh to a full charge, SoH-adjusted; 0 at full. */
    val toFullKwh: Double? = null,
    /** Usable pack capacity after wear (SoH), kWh. */
    val usableCapacityKwh: Double? = null,
    /** Battery state of health, %. */
    val sohPercent: Float? = null,
    /** Minutes to a full charge while charging, else null. */
    val chargeEtaMin: Int? = null,
    /** A pure electric car (the type the app confirmed): the retro homes show no tank, fuel range or «Hybrid». */
    val electric: Boolean = false,
) {
    /** Battery state of health as a whole percent, null when unknown. */
    val sohWhole: Int? get() = sohPercent?.let { kotlin.math.round(it).toInt() }

    /** The range a fork theme shows: our forecast, falling back to the car's own number (null only if both are). */
    val shownEvRangeKm: Int? get() = forecastEvRangeKm ?: evRangeKm
    val shownFuelRangeKm: Int? get() = forecastFuelRangeKm ?: fuelRangeKm
    val shownTotalRangeKm: Int? get() = forecastTotalRangeKm ?: totalRangeKm

    companion object {
        // SimpleDateFormat is not thread-safe and HomeData is now built on Default as well as Main: one per call.
        private fun fmt(pattern: String) = SimpleDateFormat(pattern, Locale.getDefault())

        @Suppress("CyclomaticComplexMethod", "LongMethod") // a flat chain of null fallbacks, one per field
        fun from(
            s: DashboardUiState,
            live: DiParsData?,
            supported: List<com.bydmate.app.data.vehicle.DriveMode>? = null,
            todayKm: Double? = null,
            range: RangeInputs = RangeInputs(),
        ): HomeData {
            val soc = s.soc ?: live?.soc
            val fuelPct = s.fuelPercent ?: live?.fuelPercent
            // The single source ([MetricSources.energy]) computes the honest forecast and the energy figures once
            // (SoH-adjusted usable capacity, setting-or-live) — every fork theme reads these, so they cannot diverge.
            val mi = MetricInputs(s, live, null, null, null, 0L, MetricExtras(range = range))
            val e = MetricSources.energy(mi)
            // The non-energy live readings (cabin, drive, body) come from the one source too (see homeLive).
            val hl = homeLive(mi)
            // Car-number rules shared with the tiles (one source, no drift): the car's own figures.
            val ev = carRangeKm(mi)
            val fuel = fuelRangeKm(mi)
            val total = totalRangeKm(mi)
            val front = frontShare(live)?.toFloat()
            val mode = when (live?.workMode) { 1, 2 -> "EV"; 3 -> "HEV"; else -> null }

            val dayStart = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val week = (6 downTo 0).map { back ->
                val from = dayStart - back * 86_400_000L
                val trips = s.recentTrips.filter { it.startTs in from until from + 86_400_000L && (it.distanceKm ?: 0.0) > 0.5 }
                val km = trips.sumOf { it.distanceKm ?: 0.0 }
                val kwh = trips.sumOf { it.kwhConsumed ?: 0.0 }
                if (km > 0.5) kwh / km * 100 else null
            }
            val events = s.recentTrips.filter { (it.distanceKm ?: 0.0) > 0.05 }.take(6).map { t ->
                val km = t.distanceKm ?: 0.0
                val liters = t.fuelLiters
                val title = buildString {
                    append(if (km >= 40) "Трасса · " else "Поездка · ")
                    append(String.format(Locale.getDefault(), "%.1f км", km))
                    if (liters != null && liters > 0) append(String.format(Locale.getDefault(), " · %.1f л", liters))
                }
                val sameDay = t.startTs >= dayStart
                HomeEvent(
                    time = if (sameDay) fmt("HH:mm").format(Date(t.startTs)) else "вчера".takeIf { t.startTs >= dayStart - 86_400_000L }
                        ?: fmt("dd.MM").format(Date(t.startTs)),
                    title = title,
                    cost = t.cost?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "—",
                    fuel = (liters ?: 0.0) > 0,
                )
            }
            return HomeData(
                socPercent = soc,
                fuelPercent = fuelPct,
                evRangeKm = ev,
                fuelRangeKm = fuel,
                totalRangeKm = total,
                insideTemp = hl.insideTemp,
                outsideTemp = hl.outsideTemp,
                batteryTemp = hl.batteryTemp,
                speedKmh = hl.speedKmh,
                powerKw = hl.powerKw,
                odometerKm = hl.odometerKm,
                driveMode = mode,
                driveProfile = com.bydmate.app.fork.DriveModeSupport.current(live)?.name,
                driveProfiles = supported.orEmpty().map { it.name },
                frontShare = front,
                periodCost = String.format(Locale.getDefault(), "%.0f %s", s.totalCost, s.currencySymbol),
                periodKm = String.format(Locale.getDefault(), "%.1f км", s.totalKm),
                weekPer100 = week,
                events = events,
                currency = s.currencySymbol,
                engineRpm = hl.engineRpm,
                compressorKw = hl.compressorKw,
                acOn = hl.acOn,
                acAuto = hl.acAuto,
                todayKm = todayKm,
                gear = hl.gear,
                powerState = hl.powerState,
                autoPark = hl.autoPark,
                acTemp = hl.acTemp,
                chargingStatus = live?.chargingStatus,
                batteryPowerKw = live?.batteryPowerW?.let { it / 1000.0 },
                voltage12v = hl.voltage12v,
                insulationKohm = hl.insulationKohm,
                forecastEvRangeKm = e.forecast?.evKm,
                forecastFuelRangeKm = e.forecast?.fuelKm,
                forecastTotalRangeKm = e.forecast?.totalKm,
                heldKwh = e.packKwh,
                toFullKwh = e.toFullKwh,
                usableCapacityKwh = e.usableKwh,
                sohPercent = e.sohPct,
                chargeEtaMin = e.chargeEtaMin,
                electric = s.vehicleKind == VehicleKind.EV,
            )
        }
    }
}

/** "21°" or "—". */
fun Int?.deg(): String = this?.let { "$it°" } ?: "—"

/** "540" or "—". */
fun Int?.orDash(): String = this?.toString() ?: "—"

/** "02.31" from milliseconds, the way tape counters read. */
fun Long?.tapeTime(): String {
    val ms = this ?: return "--.--"
    val s = (ms / 1000).toInt()
    return String.format(Locale.US, "%02d.%02d", s / 60, s % 60)
}
