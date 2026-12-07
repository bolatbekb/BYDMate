package com.bydmate.app.fork.bricks
import com.bydmate.app.fork.metrics.MetricSources
import com.bydmate.app.fork.metrics.MetricInputs
import com.bydmate.app.fork.metrics.MetricExtras
import com.bydmate.app.fork.metrics.ChargeLite
import com.bydmate.app.fork.metrics.CellsReading

import com.bydmate.app.data.dtc.DtcSavedScan
import com.bydmate.app.data.local.entity.ChargeEntity
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.demo.DemoCar
import com.bydmate.app.fork.bricks.data.BrickExtraSources
import com.bydmate.app.fork.bricks.data.brickExtrasFlow
import com.bydmate.app.fork.bricks.data.cellsReading
import com.bydmate.app.fork.bricks.data.chargeLite
import com.bydmate.app.fork.bricks.data.coolantFlow
import com.bydmate.app.fork.bricks.data.dtcCount
import com.bydmate.app.fork.bricks.data.retryDelayMs
import com.bydmate.app.fork.bricks.data.retrying
import com.bydmate.app.fork.bricks.data.tripRateFlow
import com.bydmate.app.fork.cells.data.CarProfile
import com.bydmate.app.fork.cells.data.CellsConfig
import com.bydmate.app.fork.cells.data.CheckView
import com.bydmate.app.fork.cells.data.SnapshotSummary
import com.bydmate.app.fork.cells.motors.MotorTemps
import com.bydmate.app.fork.range.ConsumptionModel
import com.bydmate.app.fork.range.RangeInputs
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.bricks.ExtraNeed
import com.bydmate.bricks.MetricValue
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class BrickExtrasTest {
    private val now = 10_000_000L

    @Suppress("LongParameterList") // a test builder, every argument defaulted
    private fun inputs(
        state: DashboardUiState = DashboardUiState(),
        live: DiParsData? = null,
        tripKm: Double? = null,
        tripKwh: Double? = null,
        started: Long? = null,
        extras: MetricExtras = MetricExtras(),
    ) = MetricInputs(state, live, tripKm, tripKwh, started, now, extras)

    @Test fun unneededSourcesNotCollected() = runTest {
        var alertsSubscribed = false
        val src = BrickExtraSources(
            flowOf(0.25), flowOf(null), flowOf(null), flowOf(null),
            flow { alertsSubscribed = true; emit(3) }, flowOf(null), flowOf(null), flowOf(0L),
        )
        val e = brickExtrasFlow(setOf(ExtraNeed.TARIFF), src).first()
        assertEquals(0.25, e.tripRate!!, 1e-9)
        assertNull(e.alertCount)
        assertFalse(alertsSubscribed)
    }

    @Test fun clockTicksEmit() = runTest {
        val src = BrickExtraSources.NONE.let {
            BrickExtraSources(it.tripRate, it.range, it.cells, it.dtcCount, it.alertCount, it.lastCharge, it.todayKm, flowOf(1L, 2L))
        }
        assertEquals(listOf(1L, 2L), brickExtrasFlow(setOf(ExtraNeed.CLOCK), src).toList().map { it.tickMs })
    }

    @Test fun cellsGate() {
        val m = SnapshotSummary(1, 0, "rest", null, "none", 50, null, false, null, null, 3340, 3300, 40, 20, 31)
        // Collection off → no reading, whatever the (now unused) profile.
        assertNull(cellsReading(CellsConfig(CarProfile.LEOPARD5_318, collect = false, 30, CheckView.WHAT_TO_DO), m))
        // Collection on → a reading regardless of model: the model no longer gates cells.
        assertEquals(
            CellsReading(40, 20, 31),
            cellsReading(CellsConfig(CarProfile.NONE, collect = true, 30, CheckView.WHAT_TO_DO), m),
        )
        assertEquals(
            CellsReading(40, 20, 31),
            cellsReading(CellsConfig(CarProfile.LEOPARD5_318, collect = true, 30, CheckView.WHAT_TO_DO), m),
        )
        // No snapshot → no reading.
        assertNull(cellsReading(CellsConfig(CarProfile.NONE, collect = true, 30, CheckView.WHAT_TO_DO), null))
    }

    @Test fun cellsOffIsNull() {
        assertNull(MetricSources.read("bat.diagSpread", inputs()))
        assertEquals(
            MetricValue.Num(42.0),
            MetricSources.read("bat.diagSpread", inputs(extras = MetricExtras(cells = CellsReading(42, 20, 31)))),
        )
        assertEquals(
            MetricValue.Span(20.0, null, 31.0),
            MetricSources.read("bat.diagProbes", inputs(extras = MetricExtras(cells = CellsReading(42, 20, 31)))),
        )
    }

    @Test fun tripCostFromRate() {
        val ev = DashboardUiState(currencySymbol = "BYN")
        assertEquals(
            MetricValue.Money(2.0, "BYN"),
            MetricSources.read("trip.cost", inputs(state = ev, tripKwh = 8.0, extras = MetricExtras(tripRate = 0.25))),
        )
        assertNull(
            MetricSources.read(
                "trip.cost",
                inputs(state = ev.copy(vehicleKind = VehicleKind.HYBRID), tripKwh = 8.0, extras = MetricExtras(tripRate = 0.25)),
            ),
        )
    }

    @Test fun rangeRealUsesPredictor() = assertEquals(
        MetricValue.Num(120.0),
        MetricSources.read(
            "range.real",
            inputs(
                state = DashboardUiState(soc = 50, evRangeKm = 200),
                extras = MetricExtras(range = RangeInputs(ConsumptionModel(kwhPerKm = 0.2, evKmSeen = 400.0), null, 60.0, 10)),
            ),
        ),
    )

    @Test fun lastChargeIsFirstCompleted() = assertEquals(
        ChargeLite(30.0, 80, 1L, 2L, 5.0),
        chargeLite(
            listOf(
                ChargeEntity(startTs = 9L, status = "SUSPENDED"),
                ChargeEntity(startTs = 1L, endTs = 2L, socEnd = 80, kwhCharged = 30.0, cost = 5.0),
            ),
        ),
    )

    @Test fun tripRateRecoversAfterFailure() = runTest {
        val pricing = MutableStateFlow(0L)
        var calls = 0
        val rates = mutableListOf<Double?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            tripRateFlow(MutableStateFlow(5L), pricing, now = { 0L }) { ts ->
                calls++
                if (calls == 1 || ts != 5L) throw IOException("db") else 0.25
            }.collect { rates += it }
        }
        pricing.value = 1L
        assertEquals(listOf(null, 0.25), rates)
    }

    @Test fun failingDbFlowRetriesAndRecovers() = runTest {
        var attempts = 0
        val f = kotlinx.coroutines.flow.flow {
            attempts++
            if (attempts == 1) throw IOException("db")
            emit(7)
        }
        assertEquals(listOf<Int?>(null, 7), f.retrying("test", null).toList())
        assertEquals(2, attempts)
    }

    @Test fun dtcCountUnknownAfterEraseSinceScan() {
        val scan = DtcSavedScan(at = 100L, total = 3, results = emptyList())
        assertNull(dtcCount(null, null))
        assertEquals(0, dtcCount(scan, null))
        assertEquals(0, dtcCount(scan, 50L)) // erased before the scan: the scan stands
        assertNull(dtcCount(scan, 100L)) // the author's rule: erasedAt >= scan time
        assertNull(dtcCount(scan, 150L))
    }

    @Test fun retryDelaysGrowToThirtySeconds() {
        assertEquals(2_000L, retryDelayMs(0))
        assertEquals(4_000L, retryDelayMs(1))
        assertEquals(30_000L, retryDelayMs(20))
    }

    @Test fun tripCostWiredThroughValuesFlow() = runTest {
        val src = BrickExtraSources.NONE.let {
            BrickExtraSources(flowOf(0.25), it.range, it.cells, it.dtcCount, it.alertCount, it.lastCharge, it.todayKm, it.clock)
        }
        val values = brickValuesFlow(
            flowOf(DashboardUiState(currencySymbol = "BYN")), flowOf(null), flowOf(null), flowOf(8.0), flowOf(null),
            setOf("trip.cost"), src, EmptyCoroutineContext,
        ).first()
        assertEquals(mapOf("trip.cost" to MetricValue.Money(2.0, "BYN")), values)
    }

    @Test fun coolantPolledOnlyOnLeopard5() = runTest {
        var reads = 0
        val off = coolantFlow(flowOf(false), pollMs = 10L) { reads++; 85 }.first()
        assertNull(off)
        assertEquals(0, reads)
        assertEquals(85, coolantFlow(flowOf(true), pollMs = 10L) { reads++; 85 }.first())
        assertEquals(1, reads)
        // a failed read is null, not a crash
        assertNull(coolantFlow(flowOf(true), pollMs = 10L) { throw IOException("helper") }.first())
    }

    @Test fun coolantAndFuelWeekFromExtras() = runTest {
        val src = BrickExtraSources.NONE.let {
            BrickExtraSources(
                it.tripRate, it.range, it.cells, it.dtcCount, it.alertCount, it.lastCharge, it.todayKm, it.clock,
                coolant = flowOf(85), fuelWeek = flowOf(5.8),
            )
        }
        val e = brickExtrasFlow(setOf(ExtraNeed.COOLANT, ExtraNeed.FUEL_WEEK), src).first()
        assertEquals(MetricValue.Num(85.0), MetricSources.read("phev.coolant", inputs(extras = e)))
        assertEquals(MetricValue.Num(5.8), MetricSources.read("phev.fuelWeek", inputs(extras = e)))
        assertNull(brickExtrasFlow(emptySet(), src).first().coolantC)
    }

    @Test fun motorTempsFromTheOneSourceOnlyWhenShown() = runTest {
        var collected = false
        val temps = flow { collected = true; emit(MotorTemps(26, 37, 30, 39)) }
        val src = BrickExtraSources(
            flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(null), flowOf(0L),
            motorTemps = temps,
        )
        assertNull(brickExtrasFlow(emptySet(), src).first().motorTemps)
        assertFalse(collected) // no page shows a motor °C: the source is never subscribed
        val e = brickExtrasFlow(setOf(ExtraNeed.MOTOR_TEMPS), src).first()
        assertEquals(MotorTemps(26, 37, 30, 39), e.motorTemps)
        assertEquals(MetricValue.Num(37.0), MetricSources.read("drive.motorTempF", inputs(extras = e)))
    }

    @Test fun fuelTripWiredThroughValuesFlow() = runTest {
        fun live(fuel: Double) = DemoCar.snapshot(now).copy(fuelTotalL = fuel)
        val baseline = FuelTripBaseline()
        suspend fun at(km: Double, fuel: Double) = brickValuesFlow(
            flowOf(DashboardUiState()), flowOf(live(fuel)), flowOf(km), flowOf(null), flowOf(5L),
            setOf("phev.fuelTrip"), BrickExtraSources.NONE, EmptyCoroutineContext, baseline,
        ).first()
        assertEquals(mapOf("phev.fuelTrip" to null), at(0.0, 50.0))
        assertEquals(mapOf("phev.fuelTrip" to null), at(1.0, 50.5)) // under 3 km from the first sample
        assertEquals(mapOf("phev.fuelTrip" to MetricValue.Num(5.0)), at(20.0, 51.0))
    }
}
