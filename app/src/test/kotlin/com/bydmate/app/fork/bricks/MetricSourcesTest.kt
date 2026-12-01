package com.bydmate.app.fork.bricks

import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Metrics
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

    private fun inputs(
        state: DashboardUiState = DashboardUiState(),
        live: DiParsData? = null,
        tripKm: Double? = null,
        tripKwh: Double? = null,
        started: Long? = null,
    ) = BrickInputs(state, live, tripKm, tripKwh, started, now)

    // Keys the app reads today; the plan 3b metrics get their sources in Task 3, which drops this filter.
    private val planOneKeys = Metrics.ALL.map { it.key }.filter {
        it.startsWith("bat.") && !it.startsWith("bat.diag") || it.startsWith("climate.") && !it.contains("seat") ||
            it.startsWith("phev.") || it == "drive.speed" ||
            it.startsWith("trip.") && it != "trip.cost"
    }.toSet()

    @Test fun nullCarGivesNullNotZero() {
        val i = inputs(live = null)
        Metrics.ALL.forEach { assertNull(it.key, MetricSources.read(it.key, i)) }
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

    @Test fun everyCatalogKeyIsReadable() {
        val live = car(
            batteryPowerW = 5000.0, power = 5.0, mileageEvKm = 3000, mileageHevKm = 1000,
            minBatTemp = 25, avgBatTemp = 27, maxBatTemp = 30, acStatus = 1, workMode = 1,
        ).copy(
            soc = 60, speed = 50, insideTemp = 22, exteriorTemp = 10, acTemp = 21, fanLevel = 3, acCirc = 1,
            acDefrostFront = 0, acCtrlMode = 0, insulationKohm = 900, hvVoltage = 400, hvCurrent = 12.0,
            bmsMaxChargeKw = 80.0, bmsMaxDischargeAllowKw = 150.0, compressorW = 1500,
            batteryRemainKwh = 20.0, fuelPercent = 70, fuelRangeKm = 400, fuelTotalL = 33.3, engineRpm = 1200,
        )
        val state = DashboardUiState(
            soc = 61, currentSoh = 97.0f, cellVoltageDelta = 0.01, tripDistanceKm = 10.0,
            consumption = 15.0, avgBatTemp = 28, insulationKohm = 950, insideTemp = 23, exteriorTemp = 11,
        )
        val i = inputs(state = state, live = live, tripKm = 12.0, tripKwh = 2.0, started = now - 600_000L)
        Metrics.ALL.filter { it.key in planOneKeys }.forEach { assertNotNull(it.key, MetricSources.read(it.key, i)) }
    }

    @Test fun everyGraphableMetricReadsFromLiveAlone() {
        val live = car(batteryPowerW = 5000.0, power = 5.0, mileageEvKm = 1, mileageHevKm = 1).copy(
            soc = 50, speed = 60, insideTemp = 22, exteriorTemp = 10, maxCellVoltage = 3.31, minCellVoltage = 3.30,
            hvVoltage = 500, hvCurrent = 10.0, batteryRemainKwh = 40.0, compressorW = 1500,
            fuelPercent = 60, engineRpm = 1200,
        )
        val i = BrickInputs(DashboardUiState(), live, null, null, null, now)
        Metrics.ALL.filter { it.graphable && it.key in planOneKeys }.forEach {
            assertTrue(it.key, MetricSources.read(it.key, i) is MetricValue.Num)
        }
    }
}
