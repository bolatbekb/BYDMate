package com.bydmate.app.fork.bricks
import com.bydmate.app.fork.metrics.MetricSources
import com.bydmate.app.fork.metrics.MetricInputs
import com.bydmate.app.fork.metrics.MetricExtras
import com.bydmate.app.fork.metrics.ChargeLite
import com.bydmate.app.fork.metrics.CellsReading

import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.demo.DemoCar
import com.bydmate.app.fork.cells.motors.MotorTemps
import com.bydmate.app.fork.range.ConsumptionModel
import com.bydmate.app.fork.range.RangeInputs
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.TankCurve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetricSourcesTest {
    private val now = 10_000_000L

    @Suppress("LongParameterList") // a test fixture with a default for every field
    private fun car(
        batteryPowerW: Double? = null,
        power: Double? = null,
        mileageEvKm: Int? = null,
        mileageHevKm: Int? = null,
        minBatTemp: Int? = null,
        avgBatTemp: Int? = null,
        maxBatTemp: Int? = null,
        acStatus: Int? = null,
        workMode: Int? = null,
    ) = DiParsData(
        soc = null, speed = null, mileage = null, power = power, chargeGunState = null,
        maxBatTemp = maxBatTemp, avgBatTemp = avgBatTemp, minBatTemp = minBatTemp,
        chargingStatus = null, batteryCapacityKwh = null, totalElecConsumption = null,
        voltage12v = null, maxCellVoltage = null, minCellVoltage = null, exteriorTemp = null,
        gear = null, powerState = null, insideTemp = null, acStatus = acStatus, acTemp = null,
        fanLevel = null, acCirc = null, doorFL = null, doorFR = null, doorRL = null, doorRR = null,
        windowFL = null, windowFR = null, windowRL = null, windowRR = null, sunroof = null,
        trunk = null, hood = null, seatbeltFL = null, lockFL = null, tirePressFL = null,
        tirePressFR = null, tirePressRL = null, tirePressRR = null, driveMode = null,
        workMode = workMode, autoPark = null, rain = null, lightLow = null, drl = null,
        batteryPowerW = batteryPowerW, mileageEvKm = mileageEvKm, mileageHevKm = mileageHevKm,
    )

    @Suppress("LongParameterList") // a test builder, every argument defaulted
    private fun inputs(
        state: DashboardUiState = DashboardUiState(),
        live: DiParsData? = null,
        tripKm: Double? = null,
        tripKwh: Double? = null,
        started: Long? = null,
        extras: MetricExtras = MetricExtras(),
    ) = MetricInputs(state, live, tripKm, tripKwh, started, now, extras)

    @Test fun nullCarGivesNullNotZero() {
        val i = inputs(live = null)
        Metrics.ALL.filterNot { it.key in setOf("period.km", "period.cost", "period.trips") }
            .forEach { assertNull(it.key, MetricSources.read(it.key, i)) }
    }

    @Test fun graphableReadFromLiveAlone() {
        val live = DemoCar.snapshot(now).copy(chargingStatus = 2, batteryPowerW = -50_000.0)
        Metrics.ALL.filter { it.graphable && Metrics.available(it, isPhev = true, cellDiag = true) }.forEach {
            val i = MetricInputs(DashboardUiState(), live, null, null, null, now)
            assertNotNull(it.key, MetricSources.read(it.key, i))
        }
    }

    @Test fun gearAndBody() {
        val l = DemoCar.snapshot(now)
        assertEquals(MetricValue.Code(l.gear!!), MetricSources.read("drive.gear", inputs(live = l)))
        assertEquals(MetricValue.Flag(true), MetricSources.read("body.lock", inputs(live = l))) // demo lockFL = 2
        assertEquals(MetricValue.Flag(false), MetricSources.read("body.trunk", inputs(live = l))) // demo trunk = 2
        assertEquals(
            MetricValue.Multi(listOf(248.0, 250.0, 175.0, 246.0)), // demo RL low (1,75 бар), see DemoCar
            MetricSources.read("tyre.pressure", inputs(live = l)),
        )
        assertEquals(
            MetricValue.Multi(listOf(1.0, 1.0, null, null, null)),
            MetricSources.read("cabin.belts", inputs(live = l)),
        )
    }

    @Test fun chargeSocLiveOnlyWhileCharging() {
        val l = DemoCar.snapshot(now).copy(soc = 64)
        val x = MetricExtras(lastCharge = ChargeLite(kwh = 30.0, socEnd = 80, startMs = 0L, endMs = 1L, cost = null))
        assertNull(MetricSources.read("charge.soc", inputs(live = l.copy(chargingStatus = 0), extras = x)))
        assertEquals(
            MetricValue.Num(64.0),
            MetricSources.read("charge.soc", inputs(live = l.copy(chargingStatus = 2), extras = x)),
        )
    }

    @Test fun invalidEnumReadingsAreUnknown() {
        val l = DemoCar.snapshot(now).copy(
            seatbeltFL = 2, seatbeltFR = null, seatbeltRL = 0, seatbeltRM = 0, seatbeltRR = 0,
            occupancyFL = 2, occupancyFR = 1, occupancyRL = 1, occupancyRM = 1, occupancyRR = 1,
            doorFL = 2, doorFR = 2, doorRL = 2, doorRR = 2,
        )
        // invalid driver belt (2): unknown, not «all buckled»
        assertNull(MetricSources.read("cabin.belts", inputs(live = l)))
        // invalid door readings: unknown, not «closed»
        assertNull(MetricSources.read("body.doors", inputs(live = l)))
        val mixed = l.copy(doorFL = 1, occupancyRL = 7)
        assertEquals(
            MetricValue.Multi(listOf(1.0, null, null, null)),
            MetricSources.read("body.doors", inputs(live = mixed)),
        )
        assertEquals(
            MetricValue.Multi(listOf(1.0, 0.0, null, 0.0, 0.0)),
            MetricSources.read("cabin.seats", inputs(live = mixed)),
        )
    }

    @Test fun chargePowerOnlyWhileCharging() {
        val l = DemoCar.snapshot(now)
        assertNull(
            MetricSources.read("charge.power", inputs(live = l.copy(chargingStatus = 0, batteryPowerW = -50_000.0))),
        )
        assertEquals(
            MetricValue.Num(50.0),
            MetricSources.read("charge.power", inputs(live = l.copy(chargingStatus = 2, batteryPowerW = -50_000.0))),
        )
    }

    @Test fun periodKwh100NullWithoutKm() =
        assertNull(
            MetricSources.read("period.kwh100", inputs(state = DashboardUiState(totalKm = 0.0, avgConsumption = 0.0))),
        )

    @Test fun tripFuelIsTheTripLitresPer100() {
        assertEquals(MetricValue.Num(6.5), MetricSources.read("trip.fuel", inputs().copy(fuelTripL100 = 6.5)))
        assertNull(MetricSources.read("trip.fuel", inputs()))
    }

    // the same l/100 as the author's period card: the period's litres over the km of the trips that know them
    @Test fun periodFuelIsThePeriodLitresPer100() {
        assertEquals(
            MetricValue.Num(6.0),
            MetricSources.read("period.fuel", inputs(state = DashboardUiState(periodLiters = 12.0, periodLitersKm = 200.0))),
        )
        assertNull(MetricSources.read("period.fuel", inputs(state = DashboardUiState(periodLitersKm = 200.0))))
        assertNull(MetricSources.read("period.fuel", inputs(state = DashboardUiState(periodLiters = 12.0, periodLitersKm = 0.0))))
    }

    @Test fun tripCostMoneyOnEvOnly() {
        val x = MetricExtras(tripRate = 0.25)
        assertEquals(
            MetricValue.Money(2.5, "BYN"),
            MetricSources.read("trip.cost", inputs(tripKwh = 10.0, extras = x)),
        )
        assertNull(
            MetricSources.read(
                "trip.cost",
                inputs(state = DashboardUiState(vehicleKind = VehicleKind.HYBRID), tripKwh = 10.0, extras = x),
            ),
        )
    }

    @Test fun lastChargeAndCells() {
        val x = MetricExtras(
            lastCharge = ChargeLite(kwh = 30.0, socEnd = 80, startMs = 0L, endMs = 3_600_000L, cost = 7.5),
            cells = CellsReading(spreadMv = 12, probeMinC = 21, probeMaxC = 24),
        )
        val i = inputs(extras = x)
        assertNull(MetricSources.read("charge.soc", i)) // no charge running: «—», not the last socEnd
        assertEquals(MetricValue.Num(30.0), MetricSources.read("charge.gained", i))
        assertEquals(MetricValue.Num(60.0), MetricSources.read("charge.duration", i))
        assertEquals(MetricValue.Money(7.5, "BYN"), MetricSources.read("charge.cost", i))
        assertEquals(MetricValue.Num(12.0), MetricSources.read("bat.diagSpread", i))
        assertEquals(MetricValue.Span(21.0, null, 24.0), MetricSources.read("bat.diagProbes", i))
        val running = MetricExtras(lastCharge = ChargeLite(1.0, 50, 0L, null, null))
        assertNull(MetricSources.read("charge.duration", inputs(extras = running)))
        val backwards = MetricExtras(lastCharge = ChargeLite(1.0, 50, 3_600_000L, 0L, null))
        assertNull(MetricSources.read("charge.duration", inputs(extras = backwards)))
    }

    @Test fun splitAndMotorTemps() {
        val l = car().copy(motorCurrentFront = -10f, motorCurrentRear = 30f, motorTempFront = -40, motorTempRear = 60)
        assertEquals(MetricValue.Num(25.0), MetricSources.read("drive.split", inputs(live = l)))
        // motor °C come only from the one source (extras), never the raw live fids
        assertNull(MetricSources.read("drive.motorTempR", inputs(live = l)))
        val src = MetricExtras(motorTemps = MotorTemps(inverterFront = 26, motorFront = -40, inverterRear = 30, motorRear = 39))
        assertNull(MetricSources.read("drive.motorTempF", inputs(live = l, extras = src)))
        assertEquals(MetricValue.Num(39.0), MetricSources.read("drive.motorTempR", inputs(live = l, extras = src)))
        assertEquals(MetricValue.Num(26.0), MetricSources.read("drive.invTempF", inputs(live = l, extras = src)))
        assertEquals(MetricValue.Num(30.0), MetricSources.read("drive.invTempR", inputs(live = l, extras = src)))
        assertNull(MetricSources.read("tyre.temp", inputs(live = l)))
        val idle = car().copy(motorCurrentFront = 0f, motorCurrentRear = 0f)
        assertNull(MetricSources.read("drive.split", inputs(live = idle)))
    }

    @Test fun powerPrefersBatteryPowerW() =
        assertEquals(
            MetricValue.Num(12.5),
            MetricSources.read("bat.power", inputs(live = car(batteryPowerW = 12_500.0, power = 3.0))),
        )

    @Test fun cellDeltaInMillivolts() =
        assertEquals(
            MetricValue.Num(8.0),
            MetricSources.read("bat.cellDelta", inputs(state = DashboardUiState(cellVoltageDelta = 0.008))),
        )

    @Test fun spanNullWhenAllNull() {
        assertNull(MetricSources.read("bat.temp", inputs(live = car())))
        assertEquals(
            MetricValue.Span(null, 31.0, null),
            MetricSources.read("bat.temp", inputs(live = car(avgBatTemp = 31))),
        )
    }

    @Test fun flagNullWhenSourceNull() {
        assertNull(MetricSources.read("climate.ac", inputs(live = car(acStatus = null))))
        assertEquals(MetricValue.Flag(true), MetricSources.read("climate.ac", inputs(live = car(acStatus = 1))))
        assertEquals(MetricValue.Flag(false), MetricSources.read("climate.ac", inputs(live = car(acStatus = 0))))
    }

    @Test fun evShare() =
        assertEquals(
            MetricValue.Num(75.0),
            MetricSources.read("phev.evShare", inputs(live = car(mileageEvKm = 3000, mileageHevKm = 1000))),
        )

    @Test fun evShareNullWhenNothingDriven() =
        assertNull(MetricSources.read("phev.evShare", inputs(live = car(mileageEvKm = 0, mileageHevKm = 0))))

    @Test fun modeOnlyForKnownWorkModes() {
        assertEquals(MetricValue.Code(3), MetricSources.read("phev.mode", inputs(live = car(workMode = 3))))
        assertNull(MetricSources.read("phev.mode", inputs(live = car(workMode = 0))))
    }

    @Test fun durationAndAvgSpeed() {
        val i = inputs(tripKm = 20.0, started = now - 30 * 60_000L)
        assertEquals(MetricValue.Num(30.0), MetricSources.read("trip.duration", i))
        assertEquals(MetricValue.Num(40.0), MetricSources.read("trip.avgSpeed", i))
        assertNull(MetricSources.read("trip.duration", inputs(tripKm = 20.0)))
        assertNull(MetricSources.read("trip.avgSpeed", inputs(tripKm = 20.0, started = now - 30_000L)))
    }

    private fun tankInputs(pct: Int, tankL: Double?, curve: TankCurve?) = inputs(
        state = DashboardUiState(fuelPercent = pct),
        extras = MetricExtras(range = RangeInputs(ConsumptionModel(), tankL, null, 20, curve)),
    )

    @Test fun tankLitresFollowTheCurveAndMarkEstimates() {
        // bottom-heavy: 0–50 % holds 36 of 60 L; bins 0–50 % confident, the rest not yet
        val curve = TankCurve(60.0, List(10) { if (it < 5) 7.2 else 4.8 }, List(10) { if (it < 5) 3 else 1 }, 0.0)
        assertEquals(MetricValue.Num(36.0 - 7.2 * 0.6), MetricSources.read("phev.fuelLitres", tankInputs(44, 60.0, curve)))
        assertEquals(MetricValue.Num(24.0 + 7.2 * 0.6), MetricSources.read("phev.fuelToFull", tankInputs(44, 60.0, curve)))
        val upper = MetricSources.read("phev.fuelLitres", tankInputs(64, 60.0, curve)) as MetricValue.Num
        assertEquals(36.0 + 4.8 + 4.8 * 0.4, upper.v, 1e-9)
        assertTrue(upper.approx)
    }

    @Test fun tankLitresWithoutACurveAreTheOldLinearEstimate() {
        // exactly the old numbers, now marked as estimates
        assertEquals(MetricValue.Num(38.4, approx = true), MetricSources.read("phev.fuelLitres", tankInputs(64, 60.0, null)))
        assertEquals(MetricValue.Num(60.0 - 38.4, approx = true), MetricSources.read("phev.fuelToFull", tankInputs(64, 60.0, null)))
        // a stale curve (built for 50 L) is ignored
        val stale = TankCurve(50.0, List(10) { 5.0 }, List(10) { 3 }, 0.0)
        assertEquals(MetricValue.Num(38.4, approx = true), MetricSources.read("phev.fuelLitres", tankInputs(64, 60.0, stale)))
        assertNull(MetricSources.read("phev.fuelLitres", tankInputs(64, null, null)))
    }

    @Test fun everyCatalogKeyIsReadable() {
        val live = car(
            batteryPowerW = 5000.0, power = 5.0, mileageEvKm = 3000, mileageHevKm = 1000,
            minBatTemp = 25, avgBatTemp = 27, maxBatTemp = 30, acStatus = 1, workMode = 1,
        ).copy(
            soc = 60, speed = 50, insideTemp = 22, exteriorTemp = 10, acTemp = 21, fanLevel = 3, acCirc = 1,
            acDefrostFront = 0, acCtrlMode = 0, insulationKohm = 900, hvVoltage = 400, hvCurrent = 12.0,
            bmsMaxChargeKw = 80.0, bmsMaxDischargeAllowKw = 150.0, compressorW = 1500,
            batteryRemainKwh = 20.0, fuelPercent = 70, fuelRangeKm = 400, fuelTotalL = 33.3, engineRpm = 1200,
            evRangeKm = 300, voltage12v = 13.8, seatHeatDriver = 1, seatHeatPassenger = 0, seatVentDriver = 0,
            seatVentPassenger = 2, gear = 4, driveMode = 1, motorCurrentFront = 10f, motorCurrentRear = 20f,
            motorRpmFront = 3000, motorRpmRear = 3100, motorTempFront = 50, motorTempRear = 51,
            inverterTempFront = 40, inverterTempRear = 41, pedalAccel = 20, pedalBrake = 0,
            tirePressFL = 250, tirePressFR = 250, tirePressRL = 250, tirePressRR = 250,
            tyreTempFL = 20, tyreTempFR = 20, tyreTempRL = 20, tyreTempRR = 20, lockFL = 2,
            doorFL = 0, doorFR = 0, doorRL = 0, doorRR = 0, trunk = 2, frontTrunk = 2, hood = 0,
            windowFL = 0, windowFR = 0, windowRL = 0, windowRR = 0, sunroof = 0,
            seatbeltFL = 1, occupancyFL = 2, occupancyFR = 1, occupancyRL = 1, occupancyRM = 1, occupancyRR = 1,
            lightLow = 1, lightHigh = 0, drl = 1, wiperRelay = 0, keyBatteryStatus = 0, chargingStatus = 2,
        )
        val state = DashboardUiState(
            soc = 61, currentSoh = 97.0f, cellVoltageDelta = 0.01, tripDistanceKm = 10.0,
            consumption = 15.0, avgBatTemp = 28, insulationKohm = 950, insideTemp = 23, exteriorTemp = 11,
            totalKm = 120.0, avgConsumption = 16.0, periodLiters = 6.0, periodLitersKm = 100.0,
        )
        val extras = MetricExtras(
            tripRate = 0.2, range = RangeInputs(ConsumptionModel(), tankL = 60.0, capacityKwh = 60.0, reservePct = 20),
            cells = CellsReading(10, 20, 25), dtcCount = 0, alertCount = 0,
            lastCharge = ChargeLite(20.0, 80, now - 3_600_000L, now, 5.0), todayKm = 12.3,
            coolantC = 85, fuelWeekL100 = 5.8, motorTemps = MotorTemps(40, 50, 41, 51),
        )
        val i = inputs(
            state = state, live = live, tripKm = 12.0, tripKwh = 2.0, started = now - 600_000L, extras = extras,
        ).copy(fuelTripL100 = 6.5)
        Metrics.ALL.forEach { assertNotNull(it.key, MetricSources.read(it.key, i)) }
    }

    @Test fun batteryRemainDerivesFromSocWhenTheBmsFidReadsZero() {
        // Leopard 5/8 (and hybrids generally) never fill the BMS remaining-energy fid — it is a flat 0.
        // The tile must derive soc × capacity instead of showing a useless 0, matching «Слои»/«Graphite».
        val l5 = car().copy(soc = 46, batteryRemainKwh = 0.0, batteryCapacityKwh = 72.9)
        assertEquals(
            MetricValue.Num(72.9 * 46 / 100.0),
            MetricSources.read("bat.remain", inputs(live = l5)),
        )
        // a real BMS figure (EV where the fid works) is used as-is, capped at capacity
        val ev = car().copy(soc = 80, batteryRemainKwh = 55.0, batteryCapacityKwh = 72.9)
        assertEquals(MetricValue.Num(55.0), MetricSources.read("bat.remain", inputs(live = ev)))
        // SoH (96 %) shrinks the derived estimate: 72.9 × 0.96 × 46/100
        assertEquals(
            MetricValue.Num(72.9 * 0.96 * 46 / 100.0),
            MetricSources.read("bat.remain", inputs(state = DashboardUiState(currentSoh = 96.0f), live = l5)),
        )
        // soc from the dashboard state when the live frame has none
        val stateSoc = car().copy(soc = null, batteryRemainKwh = 0.0, batteryCapacityKwh = 60.0)
        assertEquals(
            MetricValue.Num(60.0 * 50 / 100.0),
            MetricSources.read("bat.remain", inputs(state = DashboardUiState(soc = 50), live = stateSoc)),
        )
        // nothing known → no tile (dash), never a fake 0
        assertNull(MetricSources.read("bat.remain", inputs(live = car().copy(soc = null, batteryRemainKwh = 0.0))))
    }

    @Test fun everyGraphableMetricReadsFromLiveAlone() {
        val live = car(batteryPowerW = 5000.0, power = 5.0, mileageEvKm = 1, mileageHevKm = 1).copy(
            soc = 50, speed = 60, insideTemp = 22, exteriorTemp = 10, maxCellVoltage = 3.31, minCellVoltage = 3.30,
            hvVoltage = 500, hvCurrent = 10.0, batteryRemainKwh = 40.0, compressorW = 1500,
            fuelPercent = 60, engineRpm = 1200, motorRpmFront = 2000, motorRpmRear = 2000, pedalAccel = 10,
            voltage12v = 13.9, chargingStatus = 2,
        )
        val i = MetricInputs(DashboardUiState(), live, null, null, null, now)
        Metrics.ALL.filter { it.graphable }.forEach {
            assertTrue(it.key, MetricSources.read(it.key, i) is MetricValue.Num)
        }
    }

    @Test fun energySnapshotSohAwareFields() {
        val state = DashboardUiState(soc = 78, currentSoh = 90.0f)
        val live = car().copy(soc = 78, batteryRemainKwh = 0.0, batteryCapacityKwh = 30.0, chargingStatus = 2, batteryPowerW = -7500.0)
        val extras = MetricExtras(range = RangeInputs(ConsumptionModel(), tankL = null, capacityKwh = 30.0, reservePct = 18))
        val e = MetricSources.energy(inputs(state = state, live = live, extras = extras))
        assertEquals(27.0, e.usableKwh!!, 1e-9) // 30 × 0.90
        assertEquals(27.0 * 0.78, e.packKwh!!, 1e-9) // no BMS figure → 78 % of the usable pack
        assertEquals(27.0 - 27.0 * 0.78, e.toFullKwh!!, 1e-9)
        assertEquals(48, e.chargeEtaMin) // ceil((100−78)/100 × 27 / 7.5 × 60)
        assertEquals(90.0f, e.sohPct)
        assertNotNull(e.forecast)
    }

    @Test fun energyFullWornPackReadsZeroToFull() {
        val state = DashboardUiState(currentSoh = 90.0f)
        val live = car().copy(soc = 100, batteryRemainKwh = 27.0, batteryCapacityKwh = 30.0)
        val extras = MetricExtras(range = RangeInputs(ConsumptionModel(), tankL = null, capacityKwh = 30.0, reservePct = 18))
        val e = MetricSources.energy(inputs(state = state, live = live, extras = extras))
        assertEquals(0.0, e.toFullKwh!!, 1e-9) // held (BMS 27, capped at usable) == usable 27
    }

    @Test fun energyForecastMatchesRangeRealKey() {
        val state = DashboardUiState(soc = 72, fuelPercent = 64)
        val live = car().copy(soc = 72, fuelPercent = 64, evRangeKm = 62, fuelRangeKm = 1118)
        val i = inputs(state = state, live = live, extras = MetricExtras(range = RangeInputs(ConsumptionModel(), tankL = 60.0, capacityKwh = 31.8, reservePct = 18)))
        val e = MetricSources.energy(i)
        assertEquals(MetricValue.Num(e.forecast!!.totalKm!!.toDouble()), MetricSources.read("range.real", i))
    }
}
