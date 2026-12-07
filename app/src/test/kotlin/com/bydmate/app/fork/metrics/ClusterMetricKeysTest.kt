package com.bydmate.app.fork.metrics

import com.bydmate.app.fork.range.ConsumptionModel
import com.bydmate.app.fork.range.RangeInputs
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.bricks.MetricValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/** The cluster's three new metric keys resolve and agree with the single source (energy()/forecast). */
class ClusterMetricKeysTest {
    private fun num(mv: MetricValue?) = (mv as? MetricValue.Num)?.v
    private fun inputs(s: DashboardUiState, range: RangeInputs) =
        MetricInputs(s, null, null, null, null, 0L, MetricExtras(range = range))

    @Test fun realEvAndRealFuelMatchForecast() {
        val s = DashboardUiState(soc = 80, evRangeKm = 300, fuelPercent = 50, fuelRangeKm = 400)
        val range = RangeInputs(
            model = ConsumptionModel(kwhPerKm = 0.3, evKmSeen = 400.0), capacityKwh = 60.0, tankL = 50.0, reservePct = 0,
        )
        val i = inputs(s, range)
        val e = MetricSources.energy(i)
        assertNotNull(e.forecast)
        assertEquals(e.forecast?.evKm?.toDouble(), num(MetricSources.read("range.realEv", i)))
        assertEquals(e.forecast?.fuelKm?.toDouble(), num(MetricSources.read("range.realFuel", i)))
    }

    @Test fun toFullMatchesEnergy() {
        val s = DashboardUiState(soc = 80, currentSoh = 90.0f)
        val range = RangeInputs(model = ConsumptionModel(), capacityKwh = 30.0, reservePct = 0)
        val i = inputs(s, range)
        assertEquals(MetricSources.energy(i).toFullKwh, num(MetricSources.read("bat.toFull", i)))
    }
}
