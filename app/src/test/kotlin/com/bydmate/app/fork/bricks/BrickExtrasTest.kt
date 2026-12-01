package com.bydmate.app.fork.bricks

import com.bydmate.app.data.local.entity.ChargeEntity
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.fork.bricks.data.BrickExtraSources
import com.bydmate.app.fork.bricks.data.brickExtrasFlow
import com.bydmate.app.fork.bricks.data.cellsReading
import com.bydmate.app.fork.bricks.data.chargeLite
import com.bydmate.app.fork.cells.data.CarProfile
import com.bydmate.app.fork.cells.data.CellsConfig
import com.bydmate.app.fork.cells.data.CheckView
import com.bydmate.app.fork.cells.data.SnapshotSummary
import com.bydmate.app.fork.range.ConsumptionModel
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.bricks.ExtraNeed
import com.bydmate.bricks.MetricValue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class BrickExtrasTest {
    private val now = 10_000_000L

    private fun inputs(
        state: DashboardUiState = DashboardUiState(),
        live: DiParsData? = null,
        tripKm: Double? = null,
        tripKwh: Double? = null,
        started: Long? = null,
        extras: BrickExtras = BrickExtras(),
    ) = BrickInputs(state, live, tripKm, tripKwh, started, now, extras)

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
        assertNull(cellsReading(CellsConfig(CarProfile.LEOPARD5_318, collect = false, 30, CheckView.WHAT_TO_DO), m))
        assertNull(cellsReading(CellsConfig(CarProfile.NONE, collect = true, 30, CheckView.WHAT_TO_DO), m))
        assertEquals(
            CellsReading(40, 20, 31),
            cellsReading(CellsConfig(CarProfile.LEOPARD5_318, collect = true, 30, CheckView.WHAT_TO_DO), m),
        )
        assertNull(cellsReading(CellsConfig(CarProfile.LEOPARD5_318, collect = true, 30, CheckView.WHAT_TO_DO), null))
    }

    @Test fun cellsOffIsNull() {
        assertNull(MetricSources.read("bat.diagSpread", inputs()))
        assertEquals(
            MetricValue.Num(42.0),
            MetricSources.read("bat.diagSpread", inputs(extras = BrickExtras(cells = CellsReading(42, 20, 31)))),
        )
        assertEquals(
            MetricValue.Span(20.0, null, 31.0),
            MetricSources.read("bat.diagProbes", inputs(extras = BrickExtras(cells = CellsReading(42, 20, 31)))),
        )
    }

    @Test fun tripCostFromRate() {
        val ev = DashboardUiState(currencySymbol = "BYN")
        assertEquals(
            MetricValue.Money(2.0, "BYN"),
            MetricSources.read("trip.cost", inputs(state = ev, tripKwh = 8.0, extras = BrickExtras(tripRate = 0.25))),
        )
        assertNull(
            MetricSources.read(
                "trip.cost",
                inputs(state = ev.copy(vehicleKind = VehicleKind.HYBRID), tripKwh = 8.0, extras = BrickExtras(tripRate = 0.25)),
            ),
        )
    }

    @Test fun rangeRealUsesPredictor() = assertEquals(
        MetricValue.Num(120.0),
        MetricSources.read(
            "range.real",
            inputs(
                state = DashboardUiState(soc = 50, evRangeKm = 200),
                extras = BrickExtras(range = RangeInputs(ConsumptionModel(kwhPerKm = 0.2, evKmSeen = 400.0), null, 60.0, 10)),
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
}
