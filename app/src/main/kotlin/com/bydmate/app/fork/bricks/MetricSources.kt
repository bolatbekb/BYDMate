package com.bydmate.app.fork.bricks

import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.app.ui.home.HOME_SAMPLE_MS
import com.bydmate.app.ui.home.sampleBuild
import com.bydmate.bricks.MetricValue
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** fork (bricks): the catalog key -> live value, preferring the same sources as HomeData.from. */
object MetricSources {
    private fun num(v: Number?): MetricValue? = v?.let { MetricValue.Num(it.toDouble()) }

    private fun flag(src: Int?, on: (Int) -> Boolean): MetricValue? = src?.let { MetricValue.Flag(on(it)) }

    private fun durationMin(i: BrickInputs): Double? =
        i.sessionStartedAt?.let { (i.nowMs - it) / 60_000.0 }

    @Suppress("CyclomaticComplexMethod") // a flat key to source-field table
    fun read(key: String, i: BrickInputs): MetricValue? {
        val s = i.state
        val l = i.live
        return when (key) {
            "bat.soc" -> num(s.soc ?: l?.soc)
            "bat.power" -> num(l?.batteryPowerW?.let { it / 1000.0 } ?: l?.power)
            "bat.temp" -> {
                val min = l?.minBatTemp?.toDouble()
                val avg = (s.avgBatTemp ?: l?.avgBatTemp)?.toDouble()
                val max = l?.maxBatTemp?.toDouble()
                if (min == null && avg == null && max == null) null else MetricValue.Span(min, avg, max)
            }
            "bat.remain" -> num(l?.batteryRemainKwh)
            "bat.soh" -> num(s.currentSoh)
            "bat.cellDelta" -> num(
                s.cellVoltageDelta?.let { it * 1000.0 }
                    ?: l?.maxCellVoltage?.let { mx -> l.minCellVoltage?.let { mn -> (mx - mn) * 1000.0 } },
            )
            "bat.voltage" -> num(l?.hvVoltage)
            "bat.current" -> num(l?.hvCurrent)
            "bat.insulation" -> num(s.insulationKohm ?: l?.insulationKohm)
            "bat.maxCharge" -> num(l?.bmsMaxChargeKw)
            "bat.maxDischarge" -> num(l?.bmsMaxDischargeAllowKw)
            "climate.inside" -> num(s.insideTemp ?: l?.insideTemp)
            "climate.outside" -> num(s.exteriorTemp ?: l?.exteriorTemp)
            "climate.set" -> num(l?.acTemp)
            "climate.fan" -> num(l?.fanLevel)
            "climate.ac" -> flag(l?.acStatus) { it == 1 }
            "climate.auto" -> flag(l?.acCtrlMode) { it == 0 }
            "climate.recirc" -> flag(l?.acCirc) { it == 1 }
            "climate.defrost" -> flag(l?.acDefrostFront) { it == 1 }
            "climate.compressor" -> num(l?.compressorW?.let { it / 1000.0 })
            "trip.km" -> num(i.tripKm ?: s.tripDistanceKm)
            "trip.kwh" -> num(i.tripKwh)
            "trip.consumption" -> num(s.consumption)
            "trip.duration" -> num(durationMin(i))
            "trip.avgSpeed" -> {
                val d = durationMin(i)
                val km = i.tripKm ?: s.tripDistanceKm
                if (d != null && d >= 1.0 && km != null) MetricValue.Num(km / (d / 60.0)) else null
            }
            "drive.speed" -> num(l?.speed)
            "phev.fuel" -> num(s.fuelPercent ?: l?.fuelPercent)
            "phev.mode" -> l?.workMode?.takeIf { it in 1..3 }?.let { MetricValue.Code(it) }
            "phev.rpm" -> num(s.engineRpm ?: l?.engineRpm)
            "phev.fuelRange" -> num(s.fuelRangeKm ?: l?.fuelRangeKm)
            "phev.fuelTotal" -> num(s.fuelTotalL ?: l?.fuelTotalL)
            "phev.kmEv" -> num(s.mileageEvKm ?: l?.mileageEvKm)
            "phev.kmHev" -> num(s.mileageHevKm ?: l?.mileageHevKm)
            "phev.evShare" -> {
                val ev = s.mileageEvKm ?: l?.mileageEvKm
                val hev = s.mileageHevKm ?: l?.mileageHevKm
                if (ev != null && hev != null && ev + hev > 0) MetricValue.Num(ev * 100.0 / (ev + hev)) else null
            }
            else -> null
        }
    }

    fun snapshot(keys: Set<String>, i: BrickInputs): Map<String, MetricValue?> =
        keys.associateWith { read(it, i) }
}

/** The values of [keys], at most once a second, off Main, emitted only when they changed. */
fun brickValuesFlow(
    state: Flow<DashboardUiState>,
    keys: Set<String>,
    context: CoroutineContext = Dispatchers.Default,
): Flow<Map<String, MetricValue?>> =
    combine(
        state,
        TrackingService.lastData,
        TrackingService.tripDistanceKm,
        TrackingService.tripKwhConsumed,
        TrackingService.sessionStartedAt,
    ) { st, live, km, kwh, started ->
        BrickInputs(st, live, km, kwh, started, System.currentTimeMillis())
    }.sampleBuild(HOME_SAMPLE_MS, context) { MetricSources.snapshot(keys, it) }
