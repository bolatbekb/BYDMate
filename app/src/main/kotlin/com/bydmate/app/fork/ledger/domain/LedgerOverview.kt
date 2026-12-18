package com.bydmate.app.fork.ledger.domain

import java.time.YearMonth

/** The period the summary's tiles and charts cover. */
enum class SummaryPeriod { MONTH, YEAR, ALL }

/** The conventional petrol car the savings are counted against. */
data class IceBaseline(val litersPer100: Double, val pricePerLiter: Double) {
    /** What that car would spend on petrol for [km]. */
    fun cost(km: Double): Double = km * litersPer100 / 100.0 * pricePerLiter
}

/** One bar of the monthly chart: a month, or a whole year when the history is long. */
data class ChartBar(
    val month: YearMonth?,
    val year: Int,
    val electricity: Double,
    val fuel: Double,
    val other: Double,
    val km: Double,
    val current: Boolean,
) {
    val total: Double get() = electricity + fuel + other
    val costPerKm: Double? get() = if (km > 0.0) total / km else null
}

/** End of a month in the running total: own energy spend vs the petrol car's, both from the period start. */
data class CumulativePoint(val month: YearMonth, val ours: Double, val ice: Double) {
    val saved: Double get() = ice - ours
}

data class Overview(
    val period: SummaryPeriod,
    val electricity: Double,
    val fuel: Double,
    val other: Double,
    val km: Double,
    /** Months the period covers (MONTH: 1). */
    val months: Int,
    /** The previous month's total; shown for MONTH instead of the monthly average. */
    val previousMonthTotal: Double?,
    /** Mean total of the last (up to) three completed months × 12; null without a completed month. */
    val forecastYear: Double?,
    /** Petrol car's spend for the period's km; null without a baseline. */
    val iceCost: Double?,
    val bars: List<ChartBar>,
    val cumulative: List<CumulativePoint>,
) {
    val total: Double get() = electricity + fuel + other
    val energy: Double get() = electricity + fuel
    val averagePerMonth: Double? get() = if (months > 0) total / months else null
    val costPerKm: Double? get() = if (km > 0.0) total / km else null

    /** Petrol car's spend minus own energy (electricity + fuel); null without a baseline or km. */
    val saved: Double? get() = iceCost?.takeIf { km > 0.0 }?.let { it - energy }
}

object LedgerOverview {
    /** Above this many months, «all time» bars are whole years. */
    const val MAX_MONTH_BARS = 24
    private const val FORECAST_MONTHS = 3
    private const val MONTHS_IN_YEAR = 12

    /** [rows] newest first, as the state keeps them; months without a row count as empty. */
    fun build(rows: List<MonthRow>, period: SummaryPeriod, now: YearMonth, baseline: IceBaseline?): Overview {
        val byMonth = rows.associateBy { it.month }
        val inPeriod = periodRows(rows, period, now)
        val bars = bars(rows, period, now)
        val km = inPeriod.sumOf { it.km }
        return Overview(
            period = period,
            electricity = inPeriod.sumOf { it.electricity },
            fuel = inPeriod.sumOf { it.fuel },
            other = inPeriod.sumOf { it.other },
            km = km,
            months = monthsIn(rows, period, now),
            previousMonthTotal = byMonth[now.minusMonths(1)]?.total,
            forecastYear = forecast(rows, now),
            iceCost = baseline?.cost(km),
            bars = bars,
            cumulative = baseline?.let { cumulative(cumulativeRows(rows, period, now), it) }.orEmpty(),
        )
    }

    /** The months a period covers, oldest first. */
    fun periodRows(rows: List<MonthRow>, period: SummaryPeriod, now: YearMonth): List<MonthRow> = when (period) {
        SummaryPeriod.MONTH -> rows.filter { it.month == now }
        SummaryPeriod.YEAR -> rows.filter { it.month.year == now.year && !it.month.isAfter(now) }
        SummaryPeriod.ALL -> rows
    }.sortedBy { it.month }

    private fun monthsIn(rows: List<MonthRow>, period: SummaryPeriod, now: YearMonth): Int = when (period) {
        SummaryPeriod.MONTH -> 1
        // from January, or from the first month with data when the history starts this year
        SummaryPeriod.YEAR -> {
            val first = rows.minOfOrNull { it.month }
            val from = if (first != null && first.year == now.year) first.monthValue else 1
            now.monthValue - from + 1
        }
        SummaryPeriod.ALL -> rows.size
    }

    private fun forecast(rows: List<MonthRow>, now: YearMonth): Double? {
        val done = rows.filter { it.month.isBefore(now) }.sortedByDescending { it.month }.take(FORECAST_MONTHS)
        if (done.isEmpty()) return null
        return done.sumOf { it.total } / done.size * MONTHS_IN_YEAR
    }

    /** MONTH: the last 12 months with the current one marked; YEAR: this year's months; ALL: months, or years if long. */
    fun bars(rows: List<MonthRow>, period: SummaryPeriod, now: YearMonth): List<ChartBar> {
        val asc = rows.sortedBy { it.month }
        return when (period) {
            SummaryPeriod.MONTH -> asc.filter { !it.month.isBefore(now.minusMonths(MONTHS_IN_YEAR - 1L)) && !it.month.isAfter(now) }
                .map { monthBar(it, current = it.month == now) }
            SummaryPeriod.YEAR -> periodRows(rows, period, now).map { monthBar(it, current = false) }
            SummaryPeriod.ALL -> if (asc.size <= MAX_MONTH_BARS) {
                asc.map { monthBar(it, current = false) }
            } else {
                asc.groupBy { it.month.year }.map { (y, rs) ->
                    ChartBar(null, y, rs.sumOf { it.electricity }, rs.sumOf { it.fuel }, rs.sumOf { it.other }, rs.sumOf { it.km }, false)
                }
            }
        }
    }

    private fun monthBar(r: MonthRow, current: Boolean) =
        ChartBar(r.month, r.month.year, r.electricity, r.fuel, r.other, r.km, current)

    /** MONTH has no curve of its own: its running total covers the last 12 months. */
    private fun cumulativeRows(rows: List<MonthRow>, period: SummaryPeriod, now: YearMonth): List<MonthRow> =
        if (period == SummaryPeriod.MONTH) {
            rows.filter { !it.month.isBefore(now.minusMonths(MONTHS_IN_YEAR - 1L)) && !it.month.isAfter(now) }.sortedBy { it.month }
        } else {
            periodRows(rows, period, now)
        }

    fun cumulative(ascRows: List<MonthRow>, baseline: IceBaseline): List<CumulativePoint> {
        var ours = 0.0
        var ice = 0.0
        return ascRows.map { r ->
            ours += r.electricity + r.fuel
            ice += baseline.cost(r.km)
            CumulativePoint(r.month, ours, ice)
        }
    }
}
