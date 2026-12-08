package com.bydmate.app.fork.trips

import com.bydmate.app.data.local.entity.TripEntity
import java.io.File
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Обезличенная выгрузка поездок в CSV: `;`-разделитель, десятичная запятая, пустое поле для null, UTF-8 с BOM
 * (как у CSV ячеек). GPS-координат в [TripEntity] нет — трек (`TripPointEntity`) хранится отдельно и сюда не
 * включается; внутренний id машины (`byd_id`) тоже не выгружается. Только метрики поездки: расстояние, энергия,
 * бензин, SOC, температуры (в т.ч. уличные), одометр, стоимость.
 */
object TripCsv {
    const val BOM = "\uFEFF"

    private val HEADER = listOf(
        "start", "end", "distance_km", "kwh", "kwh_per_100", "hev_km",
        "soc_start", "soc_end", "avg_speed_kmh", "temp_avg_c", "ext_temp_start", "ext_temp_end",
        "bat_temp_avg", "bat_temp_min", "bat_temp_max", "odometer_start_km", "odometer_end_km",
        "fuel_liters", "fuel_total_start", "fuel_total_end", "mileage_hev_start", "mileage_hev_end",
        "cost", "fuel_cost", "source",
    )

    fun header(): String = HEADER.joinToString(";")

    fun timeFormat(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

    fun line(t: TripEntity, fmt: SimpleDateFormat = timeFormat()): String = listOf(
        fmt.format(Date(t.startTs)), t.endTs?.let { fmt.format(Date(it)) },
        dec(t.distanceKm), dec(t.kwhConsumed), dec(t.kwhPer100km), dec(t.hevKm),
        t.socStart, t.socEnd, dec(t.avgSpeedKmh), dec(t.tempAvgC), t.exteriorTemp, t.exteriorTempEnd,
        dec(t.batTempAvg), dec(t.batTempMin), dec(t.batTempMax), dec(t.odometerStartKm), dec(t.odometerEndKm),
        dec(t.fuelLiters), dec(t.fuelTotalStart), dec(t.fuelTotalEnd), dec(t.mileageHevStart), dec(t.mileageHevEnd),
        dec(t.cost), dec(t.fuelCost), t.source,
    ).joinToString(";") { it?.toString() ?: "" }

    private fun dec(v: Double?): String? =
        v?.takeIf { it.isFinite() }?.let { BigDecimal(it.toString()).toPlainString().replace('.', ',') }

    fun fileName(nowMs: Long): String =
        "bydmate-trips-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(nowMs)) + ".csv"

    /** Writes the whole list into [dir] and returns the file; a failed write leaves no partial file. */
    fun write(trips: List<TripEntity>, dir: File, nowMs: Long): File {
        dir.mkdirs()
        val file = File(dir, fileName(nowMs))
        runCatching {
            file.bufferedWriter(Charsets.UTF_8).use { w ->
                w.write(BOM + header() + "\n")
                val fmt = timeFormat()
                for (t in trips) w.write(line(t, fmt) + "\n")
            }
        }.onFailure { file.delete() }.getOrThrow()
        return file
    }
}
