package com.bydmate.app.fork.metrics

import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.fork.cells.motors.denoiseMotorRpm
import com.bydmate.app.fork.cells.motors.motorTempOrNull
import com.bydmate.app.fork.range.RangeInputs
import com.bydmate.app.fork.range.RealRange
import com.bydmate.app.fork.range.RealRangePredictor
import com.bydmate.app.fork.range.chargeMinutesToFull
import com.bydmate.app.fork.range.energyToFullKwh
import com.bydmate.app.fork.range.packEnergyKwh
import com.bydmate.app.fork.range.usableCapacityKwh
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.app.ui.dashboard.periodLitersPer100
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.beltSeats
import com.bydmate.bricks.tankApprox
import com.bydmate.bricks.tankLitres
import com.bydmate.bricks.tankToFull
import com.bydmate.bricks.tripCost

/** DiParsData.chargingStatus while a charge runs. */
private const val CHARGING = 2

/** DiParsData: doors 0 closed / 1 open; belts 0 unbuckled / 1 buckled (2 = invalid); occupancy 1 free / 2 taken. */
private val DOOR_VALUES = 0..1
private val BELT_VALUES = 0..1
private val OCCUPANCY_VALUES = 1..2
private val PERCENT = 0..100

/** fork (bricks): the catalog key -> live value, preferring the same sources as HomeData.from. */
@Suppress("TooManyFunctions") // one function per metric group, all private lookups behind one entry
object MetricSources {
    private fun num(v: Number?): MetricValue? = v?.let { MetricValue.Num(it.toDouble()) }

    /** A plausible Celsius reading, or null for a sentinel / error code (e.g. -10011, -10013, 65535). */
    private fun plausibleC(v: Double?): Double? = v?.takeIf { it in -60.0..250.0 }

    /** A temperature as a metric value, or null when the fid returned a sentinel (the sensor is then hidden). */
    private fun tempC(v: Number?): MetricValue? = plausibleC(v?.toDouble())?.let { MetricValue.Num(it) }

    private fun flag(src: Int?, on: (Int) -> Boolean): MetricValue? = src?.let { MetricValue.Flag(on(it)) }

    private fun durationMin(i: MetricInputs): Double? =
        i.sessionStartedAt?.let { (i.nowMs - it) / 60_000.0 }

    /** Fixed positions; null when no position is known. */
    private fun multi(v: List<Number?>): MetricValue? =
        if (v.all { it == null }) null else MetricValue.Multi(v.map { it?.toDouble() })

    /** Enum-like positions: only the documented values pass, anything else (an invalid reading) is unknown. */
    private fun only(v: List<Int?>, valid: IntRange): List<Int?> = v.map { it?.takeIf { x -> x in valid } }

    private fun money(v: Double?, i: MetricInputs): MetricValue? =
        v?.let { MetricValue.Money(it, i.state.currencySymbol) }

    /** Tank litres at [pct]: by the learned curve, marked «≈» while it is not confident there (or linear). */
    private fun tank(v: Double?, pct: Int?, r: RangeInputs?): MetricValue? =
        if (v == null || pct == null) null else MetricValue.Num(v, approx = tankApprox(pct, r?.tankL, r?.tankCurve))

    private fun isPhev(i: MetricInputs) = i.state.vehicleKind == VehicleKind.HYBRID

    fun read(key: String, i: MetricInputs): MetricValue? = when (key.substringBefore('.')) {
        "bat" -> battery(key, i)
        "range" -> range(key, i)
        "climate" -> climate(key, i)
        "trip" -> trip(key, i)
        "drive" -> drive(key, i)
        "tyre", "body" -> body(key, i)
        "cabin" -> cabin(key, i)
        "period" -> period(key, i)
        "health" -> health(key, i)
        "charge" -> charge(key, i)
        "phev" -> phev(key, i)
        else -> null
    }

    @Suppress("CyclomaticComplexMethod") // a flat key to source-field table
    private fun battery(key: String, i: MetricInputs): MetricValue? {
        val s = i.state
        val l = i.live
        return when (key) {
            "bat.soc" -> num(s.soc ?: l?.soc)
            "bat.power" -> num(l?.batteryPowerW?.let { it / 1000.0 } ?: l?.power)
            "bat.temp" -> {
                val min = plausibleC(l?.minBatTemp?.toDouble())
                val avg = plausibleC((s.avgBatTemp ?: l?.avgBatTemp)?.toDouble())
                val max = plausibleC(l?.maxBatTemp?.toDouble())
                if (min == null && avg == null && max == null) null else MetricValue.Span(min, avg, max)
            }
            // the BMS remaining-energy fid reads a flat 0 on hybrids (Leopard 5/8) — derive soc × capacity
            // the way «Слои»/«Graphite» do, so the tile never shows a useless 0 next to a charged pack
            "bat.remain" -> num(packEnergyKwh(l?.batteryRemainKwh, s.soc ?: l?.soc, l?.batteryCapacityKwh, s.currentSoh?.toDouble()))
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
            // kWh still to a full charge, SoH-adjusted (as energy()): the cluster's «+N кВт·ч» tail
            "bat.toFull" -> {
                val cap = i.extras.range?.capacityKwh ?: l?.batteryCapacityKwh
                val soh = s.currentSoh?.toDouble()
                num(energyToFullKwh(packEnergyKwh(l?.batteryRemainKwh, s.soc ?: l?.soc, cap, soh), cap, soh))
            }
            "bat.diagSpread" -> num(i.extras.cells?.spreadMv)
            "bat.diagProbes" -> i.extras.cells?.let { c ->
                if (c.probeMinC == null && c.probeMaxC == null) {
                    null
                } else {
                    MetricValue.Span(c.probeMinC?.toDouble(), null, c.probeMaxC?.toDouble())
                }
            }
            else -> null
        }
    }

    /** The honest EV/fuel/total forecast on the SoH-adjusted usable capacity (setting-or-live); null without range inputs. */
    private fun forecast(i: MetricInputs): RealRange? = i.extras.range?.let { r ->
        val s = i.state
        val l = i.live
        RealRangePredictor.compute(
            r.model, s.soc ?: l?.soc, s.fuelPercent ?: l?.fuelPercent,
            usableCapacityKwh(r.capacityKwh ?: l?.batteryCapacityKwh, s.currentSoh?.toDouble()),
            r.tankL, carRangeKm(i), fuelRangeKm(i), r.reservePct,
        )
    }

    @Suppress("CyclomaticComplexMethod") // a flat key -> value table
    private fun range(key: String, i: MetricInputs): MetricValue? {
        val s = i.state
        val l = i.live
        val r = i.extras.range
        val fuelPct = s.fuelPercent ?: l?.fuelPercent
        return when (key) {
            "range.car" -> num(carRangeKm(i))
            "range.fuel" -> num(fuelRangeKm(i))
            "range.total" -> num(totalRangeKm(i))
            "range.consumption" -> num(i.state.consumption)
            "range.real" -> num(forecast(i)?.totalKm)
            "range.realEv" -> num(forecast(i)?.evKm)
            "range.realFuel" -> num(forecast(i)?.fuelKm)
            // what is left, and what fits to full, shown in the range tile beside the distances (owner 2026-12-20)
            "range.batPct" -> num(s.soc ?: l?.soc)
            "range.batKwh" -> num(packEnergyKwh(l?.batteryRemainKwh, s.soc ?: l?.soc, l?.batteryCapacityKwh, s.currentSoh?.toDouble()))
            "range.fuelPct" -> num(fuelPct)
            "range.fuelL" -> tank(tankLitres(fuelPct, r?.tankL, r?.tankCurve), fuelPct, r)
            "range.batToFull" -> {
                val cap = r?.capacityKwh ?: l?.batteryCapacityKwh
                val soh = s.currentSoh?.toDouble()
                num(energyToFullKwh(packEnergyKwh(l?.batteryRemainKwh, s.soc ?: l?.soc, cap, soh), cap, soh))
            }
            "range.fuelToFull" -> tank(tankToFull(fuelPct, r?.tankL, r?.tankCurve), fuelPct, r)
            else -> null
        }
    }

    @Suppress("CyclomaticComplexMethod") // a flat key to source-field table
    private fun climate(key: String, i: MetricInputs): MetricValue? {
        val s = i.state
        val l = i.live
        return when (key) {
            "climate.inside" -> tempC(s.insideTemp ?: l?.insideTemp)
            "climate.outside" -> tempC(s.exteriorTemp ?: l?.exteriorTemp)
            "climate.set" -> num(l?.acTemp)
            "climate.fan" -> num(l?.fanLevel)
            "climate.ac" -> flag(l?.acStatus) { it == 1 }
            "climate.auto" -> flag(l?.acCtrlMode) { it == 0 }
            "climate.recirc" -> flag(l?.acCirc) { it == 1 }
            "climate.defrost" -> flag(l?.acDefrostFront) { it == 1 }
            "climate.compressor" -> num(l?.compressorW?.let { it / 1000.0 })
            "climate.seatHeatD" -> num(l?.seatHeatDriver)
            "climate.seatHeatP" -> num(l?.seatHeatPassenger)
            "climate.seatVentD" -> num(l?.seatVentDriver)
            "climate.seatVentP" -> num(l?.seatVentPassenger)
            else -> null
        }
    }

    private fun trip(key: String, i: MetricInputs): MetricValue? {
        val s = i.state
        return when (key) {
            "trip.km" -> num(i.tripKm ?: s.tripDistanceKm)
            "trip.kwh" -> num(i.tripKwh)
            "trip.consumption" -> num(s.consumption)
            "trip.fuel" -> num(i.fuelTripL100)
            "trip.duration" -> num(durationMin(i))
            "trip.avgSpeed" -> {
                val d = durationMin(i)
                val km = i.tripKm ?: s.tripDistanceKm
                if (d != null && d >= 1.0 && km != null) MetricValue.Num(km / (d / 60.0)) else null
            }
            "trip.cost" -> money(tripCost(i.tripKwh, i.extras.tripRate, isPhev(i)), i)
            else -> null
        }
    }

    private fun temp(raw: Int?): MetricValue? = num(raw?.let(::motorTempOrNull))

    @Suppress("CyclomaticComplexMethod") // a flat key to source-field table
    private fun drive(key: String, i: MetricInputs): MetricValue? {
        val l = i.live
        return when (key) {
            "drive.speed" -> num(l?.speed)
            "drive.gear" -> l?.gear?.takeIf { it in 1..4 }?.let { MetricValue.Code(it) }
            "drive.mode" -> l?.driveMode?.takeIf { it in 1..4 }?.let { MetricValue.Code(it) }
            "drive.power" -> num(l?.power)
            "drive.split" -> num(frontShare(l)?.let { it * 100.0 })
            "drive.rpmFront" -> num(denoiseMotorRpm(l?.motorRpmFront))
            "drive.rpmRear" -> num(denoiseMotorRpm(l?.motorRpmRear))
            // motor and inverter °C: the one source by the chosen car (MotorTempsSource), never the raw live fids
            "drive.motorTempF" -> temp(i.extras.motorTemps?.motorFront)
            "drive.motorTempR" -> temp(i.extras.motorTemps?.motorRear)
            "drive.invTempF" -> temp(i.extras.motorTemps?.inverterFront)
            "drive.invTempR" -> temp(i.extras.motorTemps?.inverterRear)
            "drive.accel" -> num(l?.pedalAccel?.takeIf { it in 0..100 })
            "drive.brake" -> num(l?.pedalBrake?.takeIf { it in 0..100 })
            else -> null
        }
    }

    /** Trunk and front trunk: 1 open, 3 moving (= not closed), 2 closed; anything else unknown. */
    private fun lid(v: Int?): MetricValue? = when (v) {
        1, 3 -> MetricValue.Flag(true)
        2 -> MetricValue.Flag(false)
        else -> null
    }

    @Suppress("CyclomaticComplexMethod") // a flat key to source-field table
    private fun body(key: String, i: MetricInputs): MetricValue? {
        val l = i.live ?: return null
        return when (key) {
            "tyre.pressure" -> multi(listOf(l.tirePressFL, l.tirePressFR, l.tirePressRL, l.tirePressRR))
            "tyre.temp" -> multi(listOf(l.tyreTempFL, l.tyreTempFR, l.tyreTempRL, l.tyreTempRR).map { plausibleC(it?.toDouble()) })
            "body.lock" -> l.lockFL?.takeIf { it == 1 || it == 2 }?.let { MetricValue.Flag(it == 2) }
            "body.doors" -> multi(only(listOf(l.doorFL, l.doorFR, l.doorRL, l.doorRR), DOOR_VALUES))
            "body.trunk" -> lid(l.trunk)
            "body.frunk" -> lid(l.frontTrunk)
            "body.windows" -> multi(only(listOf(l.windowFL, l.windowFR, l.windowRL, l.windowRR), PERCENT))
            "body.sunroof" -> num(l.sunroof?.takeIf { it in PERCENT })
            "body.hood" -> when (l.hood) {
                1 -> MetricValue.Flag(true)
                0 -> MetricValue.Flag(false)
                else -> null
            }
            else -> null
        }
    }

    /** Occupancy 2 = taken (1.0), 1 = free (0.0). */
    private fun seatTaken(occupancy: Int?): Double? = when (occupancy) {
        2 -> 1.0
        1 -> 0.0
        else -> null
    }

    private fun cabin(key: String, i: MetricInputs): MetricValue? {
        val l = i.live ?: return null
        val occupancy =
            only(listOf(l.occupancyFL, l.occupancyFR, l.occupancyRL, l.occupancyRM, l.occupancyRR), OCCUPANCY_VALUES)
        return when (key) {
            "cabin.belts" -> {
                val belts =
                    only(listOf(l.seatbeltFL, l.seatbeltFR, l.seatbeltRL, l.seatbeltRM, l.seatbeltRR), BELT_VALUES)
                multi(beltSeats(belts, occupancy))
            }
            "cabin.seats" -> multi(occupancy.map { seatTaken(it) })
            "cabin.lowBeam" -> flag(l.lightLow) { it == 1 }
            "cabin.highBeam" -> flag(l.lightHigh) { it == 1 }
            "cabin.drl" -> when (l.drl) {
                1 -> MetricValue.Flag(true)
                2 -> MetricValue.Flag(false)
                else -> null
            }
            "cabin.wipers" -> flag(l.wiperRelay) { it != 0 }
            else -> null
        }
    }

    /** km, cost and trips are the dashboard's period sums: 0 is a real «nothing driven». */
    private fun period(key: String, i: MetricInputs): MetricValue? {
        val s = i.state
        return when (key) {
            "period.todayKm" -> num(i.extras.todayKm)
            "period.cost" -> money(s.totalCost, i)
            "period.km" -> num(s.totalKm)
            "period.kwh100" -> if (s.totalKm > 0.0) num(s.avgConsumption) else null
            "period.fuel" -> num(periodLitersPer100(s.periodLiters, s.periodLitersKm))
            "period.trips" -> num(s.tripCount)
            else -> null
        }
    }

    private fun health(key: String, i: MetricInputs): MetricValue? = when (key) {
        "health.v12" -> num(i.state.voltage12v ?: i.live?.voltage12v)
        "health.errors" -> num(i.extras.dtcCount)
        "health.keyBattery" -> flag(i.live?.keyBatteryStatus) { it != 0 }
        "health.alerts" -> num(i.extras.alertCount)
        else -> null
    }

    private fun charge(key: String, i: MetricInputs): MetricValue? {
        val l = i.live
        val charging = l?.chargingStatus == CHARGING
        val last = i.extras.lastCharge
        return when (key) {
            "charge.power" -> if (charging) num(l?.batteryPowerW?.let { (-it / 1000.0).coerceAtLeast(0.0) }) else null
            // live only: outside a running charge «—», not the last charge's end SOC (controller ruling)
            "charge.soc" -> if (i.state.isCharging || charging) num(i.state.soc ?: l?.soc) else null
            "charge.gained" -> num(last?.kwh)
            "charge.duration" -> last?.endMs?.takeIf { it >= last.startMs }
                ?.let { end -> num((end - last.startMs) / 60_000.0) }
            "charge.cost" -> money(last?.cost, i)
            else -> null
        }
    }

    @Suppress("CyclomaticComplexMethod") // a flat key -> value table
    private fun phev(key: String, i: MetricInputs): MetricValue? {
        val s = i.state
        val l = i.live
        val pct = s.fuelPercent ?: l?.fuelPercent
        val r = i.extras.range
        return when (key) {
            "phev.fuel" -> num(pct)
            "phev.fuelLitres" -> tank(tankLitres(pct, r?.tankL, r?.tankCurve), pct, r)
            "phev.fuelToFull" -> tank(tankToFull(pct, r?.tankL, r?.tankCurve), pct, r)
            "phev.mode" -> l?.workMode?.takeIf { it in 1..3 }?.let { MetricValue.Code(it) }
            "phev.rpm" -> num(s.engineRpm ?: l?.engineRpm)
            "phev.fuelRange" -> num(s.fuelRangeKm ?: l?.fuelRangeKm)
            "phev.fuelTotal" -> num(s.fuelTotalL ?: l?.fuelTotalL)
            "phev.coolant" -> tempC(i.extras.coolantC)
            "phev.fuelTrip" -> num(i.fuelTripL100)
            "phev.fuelWeek" -> num(i.extras.fuelWeekL100)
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

    fun snapshot(keys: Set<String>, i: MetricInputs): Map<String, MetricValue?> =
        keys.associateWith { read(it, i) }

    /**
     * The battery/energy values the themes draw, computed once from the single source: the honest forecast, the
     * energy held, what is left to full, the usable capacity, SoH and the charge ETA — all on the SoH-adjusted
     * usable capacity (setting-or-live), the basis that keeps the themes from diverging. Tiles keep their own
     * per-key reads (live capacity), so their numbers are unchanged.
     */
    fun energy(i: MetricInputs): EnergyValues {
        val s = i.state
        val l = i.live
        val soh = s.currentSoh?.toDouble()
        val soc = s.soc ?: l?.soc
        val cap = i.extras.range?.capacityKwh ?: l?.batteryCapacityKwh
        val held = packEnergyKwh(l?.batteryRemainKwh, soc, cap, soh)
        return EnergyValues(
            forecast = forecast(i),
            packKwh = held,
            toFullKwh = energyToFullKwh(held, cap, soh),
            usableKwh = usableCapacityKwh(cap, soh),
            sohPct = s.currentSoh,
            chargeEtaMin = chargeMinutesToFull(
                l?.chargingStatus == CHARGING, soc, cap,
                l?.batteryPowerW?.let { it / 1000.0 } ?: l?.power, soh,
            ),
        )
    }
}

/** The themes' battery/energy snapshot from the single source ([MetricSources.energy]); a null field is a dash. */
data class EnergyValues(
    val forecast: RealRange?,
    val packKwh: Double?,
    val toFullKwh: Double?,
    val usableKwh: Double?,
    val sohPct: Float?,
    val chargeEtaMin: Int?,
)
