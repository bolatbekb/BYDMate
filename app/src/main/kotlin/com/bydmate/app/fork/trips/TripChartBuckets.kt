package com.bydmate.app.fork.trips

import com.bydmate.app.data.local.entity.TripEntity
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

/**
 * Trip-chart bucketing: turns the car's trips into per-bucket kWh/100 and l/100 for the day / week / month
 * curve. Pure logic over [TripEntity], theme-independent (used by the Graphite home). Relocated here from
 * the old C-Drive package when that theme was removed; a future trips refactor may grow this package.
 */
enum class ChartPeriod { DAY, WEEK, MONTH }

/** [fuel] == null means the fuel line is hidden; a null value inside a list is a gap. */
data class ChartSeries(
    val labels: List<String>,
    val energy: List<Double?>,
    val fuel: List<Double?>?,
    val energyMax: Double,
    val fuelMax: Double,
)

object ChartBuckets {
    private val WEEKDAYS = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
    private val DM = DateTimeFormatter.ofPattern("dd.MM")

    /** First instant of the window for [period], in [now]'s zone. */
    fun windowStart(period: ChartPeriod, now: ZonedDateTime): ZonedDateTime {
        val today = now.toLocalDate().atStartOfDay(now.zone)
        return when (period) {
            ChartPeriod.DAY -> today
            ChartPeriod.WEEK -> now.toLocalDate().minusDays(6).atStartOfDay(now.zone)
            ChartPeriod.MONTH -> now.toLocalDate().minusDays(29).atStartOfDay(now.zone)
        }
    }

    /** Exclusive end of the window: the start of tomorrow. */
    fun windowEnd(now: ZonedDateTime): ZonedDateTime =
        now.toLocalDate().plusDays(1).atStartOfDay(now.zone)

    fun build(trips: List<TripEntity>, period: ChartPeriod, now: ZonedDateTime): ChartSeries {
        val startDate = windowStart(period, now).toLocalDate()
        val n = when (period) {
            ChartPeriod.DAY -> 24
            ChartPeriod.WEEK -> 7
            ChartPeriod.MONTH -> 30
        }
        val sums = PerKmSums(n)
        for (t in trips) {
            val km = t.distanceKm?.takeIf { it > 0.0 && it.isFinite() } ?: continue
            bucketOf(Instant.ofEpochMilli(t.startTs).atZone(now.zone), period, startDate, n)?.let { sums.add(t, km, it) }
        }
        val energy = sums.energyPer100()
        val fuel = sums.fuelPer100()
        return ChartSeries(
            labels = List(n) { label(period, startDate, n, it) },
            energy = energy,
            fuel = fuel,
            energyMax = niceMax(energy.filterNotNull().maxOrNull(), 5.0, 30.0),
            fuelMax = niceMax(fuel?.filterNotNull()?.maxOrNull(), 2.0, 12.0),
        )
    }

    /**
     * The bucket of a trip that started at [local]: on DAY its hour / [hoursPerBucket] when it is
     * [startDate], else its day since [startDate]; null outside the [n] buckets. Keyed by the local
     * clock, so a DST day never shifts labels.
     */
    internal fun bucketOf(local: ZonedDateTime, period: ChartPeriod, startDate: LocalDate, n: Int, hoursPerBucket: Int = 1): Int? {
        if (period == ChartPeriod.DAY) return if (local.toLocalDate() == startDate) local.hour / hoursPerBucket else null
        val d = ChronoUnit.DAYS.between(startDate, local.toLocalDate())
        return if (d < 0 || d >= n) null else d.toInt()
    }

    private fun label(period: ChartPeriod, startDate: LocalDate, n: Int, i: Int): String = when (period) {
        ChartPeriod.DAY -> if (i % 3 == 0) String.format(Locale.US, "%02d:00", i) else ""
        ChartPeriod.WEEK -> WEEKDAYS[startDate.plusDays(i.toLong()).dayOfWeek.value - 1]
        // Counted back from today, so today always carries a label.
        ChartPeriod.MONTH -> if ((n - 1 - i) % 5 == 0) DM.format(startDate.plusDays(i.toLong())) else ""
    }

    private fun niceMax(max: Double?, step: Double, floor: Double): Double =
        maxOf(floor, if (max == null) 0.0 else ceil(max / step) * step)
}

/**
 * Per bucket: km and kWh of the trips with an energy figure, km and litres of those with a fuel one.
 * Negative kWh (regen) stays in the sums; the plotted value never drops below zero.
 */
private class PerKmSums(private val n: Int) {
    private val kmE = DoubleArray(n)
    private val kwh = DoubleArray(n)
    private val hasE = BooleanArray(n)
    private val kmF = DoubleArray(n)
    private val liters = DoubleArray(n)
    private val hasF = BooleanArray(n)
    private var anyFuel = false

    fun add(t: TripEntity, km: Double, i: Int) {
        t.kwhConsumed?.takeIf { it.isFinite() }?.let { kmE[i] += km; kwh[i] += it; hasE[i] = true }
        t.fuelLiters?.takeIf { it.isFinite() }?.let { kmF[i] += km; liters[i] += it; hasF[i] = true; anyFuel = true }
    }

    fun energyPer100(): List<Double?> = List(n) { if (hasE[it]) (kwh[it] / kmE[it] * 100.0).coerceAtLeast(0.0) else null }

    /** Fuel per 100 km uses only the km of trips that have a litres figure; null without any. */
    fun fuelPer100(): List<Double?>? =
        if (!anyFuel) null else List(n) { if (hasF[it]) (liters[it] / kmF[it] * 100.0).coerceAtLeast(0.0) else null }
}
