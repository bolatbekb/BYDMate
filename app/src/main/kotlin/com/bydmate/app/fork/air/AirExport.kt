package com.bydmate.app.fork.air

import com.bydmate.app.fork.air.data.AirSample
import com.bydmate.app.ui.graphite.AqiGrade
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The outside PM2.5 track as files for any map: a CSV (`;`, UTF-8 with BOM, dot decimals for the coordinates so map
 * importers read them) and a GeoJSON FeatureCollection of points with the time, µg/m³ and the US AQI grade.
 * fork-local.
 */
object AirExport {
    private const val BOM = "\uFEFF"
    private const val HEADER = "time;lat;lon;accuracy_m;pm25_out_ugm3;aqi_grade"

    fun timeFormat(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

    fun csv(samples: List<AirSample>): String = buildString {
        append(BOM).append(HEADER).append('\n')
        val fmt = timeFormat()
        for (s in samples) {
            append(fmt.format(Date(s.ts))).append(';')
            append(coord(s.lat)).append(';').append(coord(s.lon)).append(';')
            append(s.accuracyM?.let { "%.0f".format(Locale.ROOT, it) } ?: "").append(';')
            append(s.pm25Out).append(';').append(grade(s.pm25Out)).append('\n')
        }
    }

    fun geoJson(samples: List<AirSample>): String = buildString {
        append("{\"type\":\"FeatureCollection\",\"features\":[")
        val fmt = timeFormat()
        samples.forEachIndexed { i, s ->
            if (i > 0) append(',')
            append("{\"type\":\"Feature\",\"geometry\":{\"type\":\"Point\",\"coordinates\":[")
            append(coord(s.lon)).append(',').append(coord(s.lat)).append("]},\"properties\":{")
            append("\"time\":\"").append(fmt.format(Date(s.ts))).append("\",")
            append("\"pm25_out\":").append(s.pm25Out).append(',')
            append("\"aqi\":\"").append(grade(s.pm25Out)).append("\"}}")
        }
        append("]}")
    }

    private fun coord(v: Double): String = "%.6f".format(Locale.ROOT, v)

    private fun grade(ugm3: Int): String = AqiGrade.of(ugm3).name.lowercase(Locale.ROOT)

    fun baseName(nowMs: Long): String =
        "bydmate-pm25-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(nowMs))

    /** Both files into [dir]; a failed write leaves neither. */
    fun write(samples: List<AirSample>, dir: File, nowMs: Long): List<File> {
        dir.mkdirs()
        val base = baseName(nowMs)
        val files = listOf(File(dir, "$base.csv") to csv(samples), File(dir, "$base.geojson") to geoJson(samples))
        runCatching { files.forEach { (f, text) -> f.writeText(text, Charsets.UTF_8) } }
            .onFailure { files.forEach { it.first.delete() } }
            .getOrThrow()
        return files.map { it.first }
    }
}
