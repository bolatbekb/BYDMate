package com.bydmate.app.fork.air

import com.bydmate.app.fork.air.data.AirSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AirTrackTest {
    private val now = 1_765_000_000_000L

    @Test fun aFreshFixMakesASample() {
        val s = airSample(42, AirFix(43.238949, 76.889709, now - 5_000, 8f), now)
        assertNotNull(s)
        assertEquals(42, s!!.pm25Out)
        assertEquals(now, s.ts)
        assertEquals(8f, s.accuracyM)
    }

    @Test fun aStaleOrEmptyFixIsSkipped() {
        assertNull(airSample(42, AirFix(43.2, 76.9, now - AirTrackRecorder.FIX_FRESH_MS - 1, null), now))
        assertNull(airSample(42, AirFix(0.0, 0.0, now, null), now))
        assertNull(airSample(null, AirFix(43.2, 76.9, now, null), now))
        assertNull(airSample(42, null, now))
    }

    private val samples = listOf(
        AirSample(ts = now, lat = 43.238949, lon = 76.889709, accuracyM = 7.6f, pm25Out = 8),
        AirSample(ts = now + 60_000, lat = 43.24, lon = 76.9, accuracyM = null, pm25Out = 140),
    )

    @Test fun csvHasDotCoordinatesAndTheGrade() {
        val lines = AirExport.csv(samples).removePrefix("\uFEFF").trimEnd().lines()
        assertEquals("time;lat;lon;accuracy_m;pm25_out_ugm3;aqi_grade", lines[0])
        assertTrue(lines[1], lines[1].endsWith(";43.238949;76.889709;8;8;good"))
        assertTrue(lines[2], lines[2].endsWith(";43.240000;76.900000;;140;very_unhealthy"))
    }

    @Test fun geoJsonPointsAreLonLat() {
        val g = AirExport.geoJson(samples)
        assertTrue(g.startsWith("{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\""))
        assertTrue(g.contains("\"coordinates\":[76.889709,43.238949]"))
        assertTrue(g.contains("\"pm25_out\":140,\"aqi\":\"very_unhealthy\""))
        assertTrue(g.endsWith("]}"))
        assertEquals("{\"type\":\"FeatureCollection\",\"features\":[]}", AirExport.geoJson(emptyList()))
    }

    @Test fun writeMakesBothFiles() {
        val dir = Files.createTempDirectory("air").toFile()
        val files = AirExport.write(samples, dir, now)
        assertEquals(listOf("csv", "geojson"), files.map(File::extension))
        files.forEach { assertTrue(it.length() > 0) }
        dir.deleteRecursively()
    }

    @Test fun theRuleValueIsFreshOrNothing() {
        val pm = com.bydmate.app.data.autoservice.Pm25(inside = 12, outside = 60, levelIn = 1, levelOut = 3)
        assertEquals(60.0, AirNow.pick(AirNow.PARAM_OUT, pm, now, now)!!, 0.0)
        assertEquals(12.0, AirNow.pick(AirNow.PARAM_IN, pm, now, now)!!, 0.0)
        assertNull(AirNow.pick(AirNow.PARAM_OUT, pm, now - AirNow.STALE_MS - 1, now))
        assertNull(AirNow.pick(AirNow.PARAM_OUT, null, now, now))
        assertNull(AirNow.pick(AirNow.PARAM_OUT, pm.copy(outside = null), now, now))
    }

    @Test fun theTemplatesUseTheAqiBoundsAndKnownCommands() {
        for (lang in listOf("ru", "en", "zh", "pt", "pl", "be", "es")) {
            val rules = AirRuleTemplates.templates(lang)
            assertEquals(2, rules.size)
            rules.forEach { assertTrue(!it.enabled) }
            val dirty = com.bydmate.app.data.local.entity.TriggerDef.listFromJson(rules[0].triggers).single()
            assertEquals(AirNow.PARAM_OUT to ">", dirty.param to dirty.operator)
            assertEquals(AqiGradeCheck.SENSITIVE_UP_TO.toString(), dirty.value)
            val clean = com.bydmate.app.data.local.entity.TriggerDef.listFromJson(rules[1].triggers)
            assertEquals(listOf(AirNow.PARAM_OUT, "ACCirc"), clean.map { it.param })
            assertEquals("35", clean[0].value)
            val commands = rules.flatMap { com.bydmate.app.data.local.entity.ActionDef.listFromJson(it.actions) }.map { it.command }
            val known = com.bydmate.app.ui.automation.ACTION_COMMANDS.map { it.command }.toSet()
            commands.forEach { assertTrue(it, it in known) }
        }
        val params = com.bydmate.app.ui.automation.TRIGGER_PARAMS.map { it.param }
        assertTrue(AirNow.PARAM_OUT in params && AirNow.PARAM_IN in params)
    }

    private object AqiGradeCheck { val SENSITIVE_UP_TO = com.bydmate.app.ui.graphite.AqiGrade.SENSITIVE.upTo }
}
