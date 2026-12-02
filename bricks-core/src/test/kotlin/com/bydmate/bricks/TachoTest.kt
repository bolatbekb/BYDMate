package com.bydmate.bricks

import com.bydmate.bricks.MetricValue.Num
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TachoTest {
    private val speed = Tacho.scale("drive.speed")!!
    private val rpm = Tacho.scale("phev.rpm")!!

    @Test fun scales() {
        assertEquals(TachoScale(0.0, 200.0, null, 20.0, 1), speed)
        assertEquals(TachoScale(0.0, 6000.0, 5000.0, 1000.0, 1000), rpm)
        val m = TachoScale(0.0, 16000.0, 14000.0, 2000.0, 1000)
        assertEquals(m, Tacho.scale("drive.rpmFront"))
        assertEquals(m, Tacho.scale("drive.rpmRear"))
        assertNull(Tacho.scale("bat.soc"))
    }

    @Test fun fraction() {
        assertEquals(0.5f, Tacho.fraction(rpm, 3000.0), 0f)
        assertEquals(0f, Tacho.fraction(rpm, -50.0), 0f)
        assertEquals(1f, Tacho.fraction(rpm, 9000.0), 0f)
        assertEquals(0f, Tacho.fraction(rpm, null), 0f)
    }

    @Test fun ticks() {
        assertEquals((0..10).map { it * 20.0 }, Tacho.majorTicks(speed))
        assertEquals(240f, Tacho.SWEEP_DEG, 0f)
        assertEquals(150f, Tacho.START_DEG, 0f)
    }

    @Test fun fuel() {
        assertEquals(5.0, fuelPer100(10.0, 11.0, 20.0)!!, 1e-9)
        assertNull(fuelPer100(10.0, 10.2, 2.9))
        assertNull(fuelPer100(10.0, 9.0, 20.0))
        assertNull(fuelPer100(null, 9.0, 20.0))
        assertNull(fuelPer100(10.0, null, 20.0))
        assertNull(fuelPer100(10.0, 11.0, null))
    }

    @Test fun views() {
        val spec = BrickTypes.byId("speedo")!!
        assertEquals(VIEW_TACHO, spec.defaultViews["drive.speed"])
        assertEquals(VIEW_NUMBER, groupView(BrickSettings(), spec, "drive.speed", BrickSize.C2x1))
        assertEquals(VIEW_NUMBER, groupView(BrickSettings(), spec, "drive.speed", BrickSize.C1x1))
        assertEquals(VIEW_NUMBER, groupView(BrickSettings(), spec, "drive.speed", BrickSize.C3x1))
        assertEquals(VIEW_TACHO, groupView(BrickSettings(), spec, "drive.speed", BrickSize.M))
        assertFalse(VIEW_TACHO in groupViews(Metrics.byKey("bat.soc")!!))
        assertTrue(VIEW_TACHO in groupViews(Metrics.byKey("phev.rpm")!!))
        val rear = Metrics.byKey("drive.rpmRear")!!
        assertTrue(VIEW_TACHO in groupViews(rear))
        // a single-value brick has no dial: not offered, a saved one falls back to a number
        assertFalse(VIEW_TACHO in singleViews(rear))
        BrickSize.values().forEach { assertFalse(VIEW_TACHO in singleViewsFor(rear, it)) }
        assertEquals(VIEW_NUMBER, singleView(BrickSettings(views = mapOf("drive.rpmRear" to VIEW_TACHO)), rear, BrickSize.M))
        val bat = BrickTypes.byId("battery")!!
        assertEquals(VIEW_NUMBER, groupView(BrickSettings(views = mapOf("bat.soc" to VIEW_TACHO)), bat, "bat.soc", BrickSize.M))
    }

    @Test fun types() {
        assertEquals(listOf("drive.speed", "drive.gear", "drive.mode"), BrickTypes.byId("speedo")!!.metrics)
        assertEquals(listOf("drive.speed", "drive.gear", "drive.mode"), BrickTypes.byId("speedo")!!.defaults)
        val e = BrickTypes.byId("engine")!!
        assertEquals(listOf("phev.rpm", "phev.coolant", "phev.fuelTrip", "phev.fuelWeek"), e.metrics)
        assertEquals(e.metrics, e.defaults)
        assertTrue(e.phevOnly)
        assertEquals(VIEW_TACHO, e.defaultViews["phev.rpm"])
        val mo = BrickTypes.byId("motors")!!
        assertEquals(
            listOf("drive.rpmFront", "drive.rpmRear", "drive.motorTempF", "drive.motorTempR", "drive.invTempF", "drive.invTempR"),
            mo.metrics,
        )
        assertEquals(VIEW_TACHO, mo.defaultViews["drive.rpmFront"])
        assertEquals(CatalogGroup.CAR, mo.group)
        assertEquals(CatalogGroup.PHEV, e.group)
        val ids = BrickTypes.ALL.map { it.id }
        assertEquals(listOf("drive", "speedo", "engine", "motors"), ids.subList(ids.indexOf("drive"), ids.indexOf("drive") + 4))
        listOf("phev.coolant", "phev.fuelTrip", "phev.fuelWeek").forEach {
            val d = Metrics.byKey(it)!!
            assertEquals(Availability.PHEV, d.availability)
            assertEquals(MetricGroup.PHEV, d.group)
            assertFalse(d.graphable)
        }
    }

    @Test fun coolant() {
        assertEquals(TempLevel.COLD, TempScale.level("phev.coolant", Num(39.9)))
        assertEquals(TempLevel.WARM, TempScale.level("phev.coolant", Num(100.0)))
        assertEquals(TempLevel.HOT, TempScale.level("phev.coolant", Num(110.0)))
    }
}
