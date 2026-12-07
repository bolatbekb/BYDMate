package com.bydmate.app.ui.home

import com.bydmate.app.demo.DemoCar
import com.bydmate.app.fork.range.ConsumptionModel
import com.bydmate.app.fork.range.RangeInputs
import com.bydmate.app.ui.dashboard.DashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The honest forecast [HomeData.from] now carries for every fork theme (retro / Bricks / Graphite / «Слои»). */
class HomeDataForecastTest {

    /** No learned history → the forecast equals the car's own number, so a theme shows the car's figure (no dash). */
    @Test fun noHistoryFallsBackToCar() {
        val data = HomeData.from(
            s = DashboardUiState(soc = 100, evRangeKm = 300),
            live = null,
            range = RangeInputs(model = ConsumptionModel(), capacityKwh = 60.0, reservePct = 0), // nothing learned yet
        )
        assertEquals(300, data.forecastEvRangeKm)
        assertEquals(300, data.shownEvRangeKm)
    }

    /** With learned history the forecast is the honest figure, never above the car's number. */
    @Test fun historyIsHonestAndClampedToCar() {
        val data = HomeData.from(
            s = DashboardUiState(soc = 100, evRangeKm = 300),
            live = null,
            // full confidence (evKmSeen ≥ 400) at 0.3 kWh/km: 60 kWh / 0.3 = 200 km < the car's 300
            range = RangeInputs(model = ConsumptionModel(kwhPerKm = 0.3, evKmSeen = 400.0), capacityKwh = 60.0, reservePct = 0),
        )
        assertEquals(200, data.forecastEvRangeKm)
        assertTrue("forecast must not exceed the car", data.forecastEvRangeKm!! <= data.evRangeKm!!)
        assertEquals(200, data.shownEvRangeKm) // the theme shows our forecast
    }

    /** SoH shrinks the usable pack, so every fork theme's honest forecast is for the worn capacity. */
    @Test fun sohShrinksTheForecast() {
        val data = HomeData.from(
            s = DashboardUiState(soc = 100, evRangeKm = 300, currentSoh = 80.0f),
            live = null,
            // 80 % SoH of 60 kWh = 48 kWh usable; 48 / 0.3 = 160 km (< the car's 300, and below the 200 at full health)
            range = RangeInputs(model = ConsumptionModel(kwhPerKm = 0.3, evKmSeen = 400.0), capacityKwh = 60.0, reservePct = 0),
        )
        assertEquals(160, data.forecastEvRangeKm)
    }

    /** The car is silent → no forecast and no shown number (a dash), never a made-up value. */
    @Test fun carSilentStaysNull() {
        val data = HomeData.from(DashboardUiState(), live = null)
        assertEquals(null, data.forecastEvRangeKm)
        assertEquals(null, data.shownEvRangeKm)
    }

    /** HomeData carries the single source's energy figures, SoH-adjusted, so every theme reads one value. */
    @Test fun carriesEnergyFieldsFromTheSingleSource() {
        val live = DemoCar.snapshot().copy(
            soc = 78, batteryRemainKwh = 0.0, batteryCapacityKwh = 30.0, chargingStatus = 2, batteryPowerW = -7500.0,
        )
        val data = HomeData.from(
            s = DashboardUiState(soc = 78, currentSoh = 90.0f),
            live = live,
            range = RangeInputs(model = ConsumptionModel(), capacityKwh = 30.0, reservePct = 18),
        )
        assertEquals(27.0, data.usableCapacityKwh!!, 1e-9) // 30 × 0.90
        assertEquals(27.0 * 0.78, data.heldKwh!!, 1e-9) // no BMS figure → 78 % of the usable pack
        assertEquals(90.0f, data.sohPercent)
        assertEquals(48, data.chargeEtaMin) // ceil((100−78)/100 × 27 / 7.5 × 60)
    }

    /** #4: a real BMS remaining figure is used as-is; #3: capacity falls back to the car's when unset in settings. */
    @Test fun heldPrefersBmsAndCapacityFallsBackToLive() {
        val live = DemoCar.snapshot().copy(soc = 80, batteryRemainKwh = 55.0, batteryCapacityKwh = 72.9)
        val data = HomeData.from(
            s = DashboardUiState(soc = 80),
            live = live,
            range = RangeInputs(model = ConsumptionModel(), capacityKwh = null, reservePct = 0),
        )
        assertEquals(55.0, data.heldKwh!!, 1e-9) // BMS figure (#4)
        assertEquals(72.9, data.usableCapacityKwh!!, 1e-9) // live capacity fallback (#3), no SoH
    }

    /** #7: sentinel temperatures (−10011 / 65535 / out of −60..250) become a dash, never garbage on screen. */
    @Test fun sentinelTempsAreDashed() {
        val bad = HomeData.from(DashboardUiState(insideTemp = -10011, exteriorTemp = 65535, avgBatTemp = 300), live = null)
        assertEquals(null, bad.insideTemp)
        assertEquals(null, bad.outsideTemp)
        assertEquals(null, bad.batteryTemp)
        val ok = HomeData.from(DashboardUiState(insideTemp = 22, exteriorTemp = -5, avgBatTemp = 30), live = null)
        assertEquals(22, ok.insideTemp)
        assertEquals(-5, ok.outsideTemp)
        assertEquals(30, ok.batteryTemp)
    }
}
