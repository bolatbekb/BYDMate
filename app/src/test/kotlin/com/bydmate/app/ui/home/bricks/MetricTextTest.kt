package com.bydmate.app.ui.home.bricks

import com.bydmate.app.R
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Metrics
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MetricTextTest {
    private val names = mapOf(
        "unit_bar" to "bar", "unit_psi" to "psi", "unit_deg" to "°", "unit_pct" to "%", "unit_min" to "min",
        "unit_km" to "km", "unit_kw" to "kW", "unit_v" to "V", "unit_mv" to "mV", "unit_kwh100" to "kWh/100", "unit_l100" to "l/100 km", "unit_l" to "l",
        "gear_p" to "P", "gear_d" to "D", "mode_sport" to "Sport", "state_hev" to "HEV",
        "state_locked" to "locked", "state_open" to "open", "state_low" to "low", "state_ok" to "ok",
        "state_on" to "on", "multi_closed" to "closed",
        "multi_open" to "open: %1\$d", "multi_unbuckled" to "unbuckled: %1\$d", "multi_occupied" to "taken: %1\$d",
        "multi_buckled" to "buckled",
    )
    private val str: (String) -> String = { names.getValue(it) }

    private fun f(k: String, v: MetricValue?, psi: Boolean = false) = formatMetric(k, v, str, Locale.US, psi)

    @Test fun multiTexts() {
        assertEquals("2.2…2.5 bar", f("tyre.pressure", MetricValue.Multi(listOf(220.0, 250.0, 240.0, null))))
        assertEquals("32…36 psi", f("tyre.pressure", MetricValue.Multi(listOf(220.0, 250.0, 240.0, null)), psi = true))
        assertEquals("2.5 bar", f("tyre.pressure", MetricValue.Multi(listOf(248.0, 250.0, 248.0, 249.0))))
        assertEquals("23…25°", f("tyre.temp", MetricValue.Multi(listOf(23.0, 25.0, null, 24.0))))
        assertEquals("closed", f("body.doors", MetricValue.Multi(listOf(0.0, 0.0, 0.0, 0.0))))
        assertEquals("open: 2", f("body.doors", MetricValue.Multi(listOf(1.0, 0.0, 1.0, null))))
        assertEquals("open: 1", f("body.windows", MetricValue.Multi(listOf(0.0, 30.0, 0.0, 0.0))))
        assertEquals("unbuckled: 1", f("cabin.belts", MetricValue.Multi(listOf(1.0, 0.0, null, null, null))))
        assertEquals("buckled", f("cabin.belts", MetricValue.Multi(listOf(1.0, 1.0, null, null, null))))
        assertEquals("taken: 2", f("cabin.seats", MetricValue.Multi(listOf(1.0, 1.0, 0.0, null, 0.0))))
        assertEquals("—", f("body.doors", MetricValue.Multi(listOf(null, null, null, null))))
    }

    @Test fun moneyCodesFlags() {
        assertEquals("12.35 BYN", f("trip.cost", MetricValue.Money(12.345, "BYN")))
        assertEquals("1234 BYN", f("period.cost", MetricValue.Money(1234.4, "BYN")))
        assertEquals("-5.00 BYN", f("charge.cost", MetricValue.Money(-5.0, "BYN")))
        assertEquals("P", f("drive.gear", MetricValue.Code(1)))
        assertEquals("D", f("drive.gear", MetricValue.Code(4)))
        assertEquals("Sport", f("drive.mode", MetricValue.Code(2)))
        assertEquals("HEV", f("phev.mode", MetricValue.Code(3)))
        assertEquals("—", f("drive.gear", MetricValue.Code(7)))
        assertEquals("locked", f("body.lock", MetricValue.Flag(true)))
        assertEquals("open", f("body.trunk", MetricValue.Flag(true)))
        assertEquals("low", f("health.keyBattery", MetricValue.Flag(true)))
        assertEquals("ok", f("health.keyBattery", MetricValue.Flag(false)))
        assertEquals("on", f("climate.ac", MetricValue.Flag(true)))
        assertEquals("35%", f("drive.split", MetricValue.Num(35.4)))
        assertEquals("—", f("charge.cost", null))
    }

    @Test fun units() {
        assertEquals("412 km", f("range.real", MetricValue.Num(412.4)))
        assertEquals("12.3 km", f("period.todayKm", MetricValue.Num(12.34)))
        assertEquals("16.2 kWh/100", f("period.kwh100", MetricValue.Num(16.24)))
        assertEquals("48.5 kW", f("charge.power", MetricValue.Num(48.46)))
        assertEquals("13.8 V", f("health.v12", MetricValue.Num(13.84)))
        assertEquals("12 mV", f("bat.diagSpread", MetricValue.Num(12.0)))
        assertEquals("21…24°", f("bat.diagProbes", MetricValue.Span(21.0, null, 24.0)))
        assertEquals("52°", f("drive.motorTempF", MetricValue.Num(52.0)))
        assertEquals("45 min", f("charge.duration", MetricValue.Num(45.0)))
        assertEquals("3", f("health.errors", MetricValue.Num(3.0)))
        assertEquals("2", f("climate.seatHeatD", MetricValue.Num(2.0)))
        assertEquals("85°", f("phev.coolant", MetricValue.Num(85.4)))
        assertEquals("6.5 l/100 km", f("phev.fuelTrip", MetricValue.Num(6.46)))
        assertEquals("5.8 l/100 km", f("phev.fuelWeek", MetricValue.Num(5.81)))
        assertEquals("6.5 l/100 km", f("trip.fuel", MetricValue.Num(6.46)))
        assertEquals("5.8 l/100 km", f("period.fuel", MetricValue.Num(5.81)))
        assertEquals("38 l", f("phev.fuelLitres", MetricValue.Num(38.4)))
        assertEquals("22 l", f("phev.fuelToFull", MetricValue.Num(21.6)))
        // an estimate (no confident tank curve) carries «≈»; the number itself is unchanged
        assertEquals("≈38 l", f("phev.fuelLitres", MetricValue.Num(38.4, approx = true)))
        assertEquals("≈22 l", f("phev.fuelToFull", MetricValue.Num(21.6, approx = true)))
    }

    @Test fun newLabelsAndTitles() {
        assertEquals(R.string.bricks_label_phev_coolant, metricLabelRes("phev.coolant"))
        assertEquals(R.string.bricks_label_phev_fuelTrip, metricLabelRes("phev.fuelTrip"))
        assertEquals(R.string.bricks_label_phev_fuelWeek, metricLabelRes("phev.fuelWeek"))
        assertEquals(R.string.bricks_label_trip_fuel, metricLabelRes("trip.fuel"))
        assertEquals(R.string.bricks_label_period_fuel, metricLabelRes("period.fuel"))
        assertEquals(R.string.bricks_label_phev_fuelLitres, metricLabelRes("phev.fuelLitres"))
        assertEquals(R.string.bricks_label_phev_fuelToFull, metricLabelRes("phev.fuelToFull"))
        assertEquals(R.string.bricks_title_speedo, brickTitleRes(BrickTypes.SPEEDO))
        assertEquals(R.string.bricks_title_engine, brickTitleRes(BrickTypes.ENGINE))
        assertEquals(R.string.bricks_title_motors, brickTitleRes(BrickTypes.MOTORS))
    }

    @Test fun everyKeyHasALabelAndEveryTypeATitle() {
        Metrics.ALL.forEach { assertNotEquals(it.key, R.string.bricks_label_unknown, metricLabelRes(it.key)) }
        BrickTypes.ALL.forEach { assertNotEquals(it.id, R.string.bricks_label_unknown, brickTitleRes(it.id)) }
    }
}
