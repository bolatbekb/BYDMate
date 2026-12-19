package com.bydmate.app.fork.ledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class LedgerOverviewTest {
    private val now = YearMonth.of(2026, 11)
    private val baseline = IceBaseline(litersPer100 = 10.0, pricePerLiter = 250.0)

    private fun row(m: YearMonth, e: Double = 100.0, f: Double = 50.0, o: Double = 10.0, km: Double = 100.0) =
        MonthRow(m, e, f, o, if (o > 0) mapOf(1L to o) else emptyMap(), km, null)

    /** Newest first, as the state keeps them: [count] months ending at [last]. */
    private fun history(last: YearMonth, count: Int, km: Double = 100.0) =
        (0 until count).map { row(last.minusMonths(it.toLong()), km = km) }

    @Test fun iceCostIsKmTimesConsumptionTimesPrice() {
        assertEquals(2500.0, baseline.cost(100.0), 1e-9)
    }

    @Test fun savedCountsEnergyOnlyNotOther() {
        val o = LedgerOverview.build(listOf(row(now, e = 100.0, f = 50.0, o = 99_999.0, km = 100.0)), SummaryPeriod.MONTH, now, baseline)
        assertEquals(2500.0 - 150.0, o.saved!!, 1e-9)
    }

    @Test fun savedNullWithoutBaselineOrKm() {
        assertNull(LedgerOverview.build(listOf(row(now)), SummaryPeriod.MONTH, now, null).saved)
        assertNull(LedgerOverview.build(listOf(row(now, km = 0.0)), SummaryPeriod.MONTH, now, baseline).saved)
    }

    @Test fun savedMayBeNegative() {
        val o = LedgerOverview.build(listOf(row(now, e = 5000.0, km = 100.0)), SummaryPeriod.MONTH, now, baseline)
        assertTrue(o.saved!! < 0)
    }

    @Test fun yearCoversThisYearUpToNow() {
        val rows = listOf(row(now.plusMonths(1))) + history(now, 14)
        val o = LedgerOverview.build(rows, SummaryPeriod.YEAR, now, baseline)
        assertEquals(11, o.months)
        assertEquals(11 * 160.0, o.total, 1e-9)
        assertEquals(11, o.bars.size)
        assertEquals(YearMonth.of(2026, 1), o.bars.first().month)
    }

    @Test fun yearStartingMidYearAveragesOverMonthsWithHistory() {
        val o = LedgerOverview.build(history(now, 3), SummaryPeriod.YEAR, now, baseline)
        assertEquals(3, o.months)
        assertEquals(160.0, o.averagePerMonth!!, 1e-9)
    }

    @Test fun monthShowsLastTwelveBarsWithCurrentMarked() {
        val o = LedgerOverview.build(history(now, 20), SummaryPeriod.MONTH, now, baseline)
        assertEquals(12, o.bars.size)
        assertTrue(o.bars.last().current)
        assertEquals(1, o.bars.count { it.current })
        assertEquals(160.0, o.total, 1e-9)
        assertEquals(160.0, o.previousMonthTotal!!, 1e-9)
        assertEquals(12, o.cumulative.size)
    }

    @Test fun allTimeSwitchesToYearsWhenLong() {
        assertEquals(24, LedgerOverview.build(history(now, 24), SummaryPeriod.ALL, now, null).bars.size)
        val long = LedgerOverview.build(history(now, 30), SummaryPeriod.ALL, now, null)
        assertEquals(listOf(2024, 2025, 2026), long.bars.map { it.year })
        assertNull(long.bars.first().month)
        assertEquals(30 * 160.0, long.bars.sumOf { it.total }, 1e-9)
    }

    @Test fun forecastUsesLastThreeCompletedMonths() {
        val rows = listOf(
            row(now, e = 1_000_000.0),
            row(now.minusMonths(1), e = 300.0, f = 0.0, o = 0.0),
            row(now.minusMonths(2), e = 200.0, f = 0.0, o = 0.0),
            row(now.minusMonths(3), e = 100.0, f = 0.0, o = 0.0),
            row(now.minusMonths(4), e = 9_999.0),
        )
        assertEquals(200.0 * 12, LedgerOverview.build(rows, SummaryPeriod.YEAR, now, null).forecastYear!!, 1e-9)
    }

    @Test fun forecastNullWithoutCompletedMonth() {
        assertNull(LedgerOverview.build(listOf(row(now)), SummaryPeriod.YEAR, now, null).forecastYear)
    }

    @Test fun cumulativeRunsOnEnergyAndEndsAtSaved() {
        val o = LedgerOverview.build(history(now, 3), SummaryPeriod.YEAR, now, baseline)
        assertEquals(listOf(150.0, 300.0, 450.0), o.cumulative.map { it.ours })
        assertEquals(o.saved!!, o.cumulative.last().saved, 1e-9)
    }

    @Test fun costPerKmNullWithoutKm() {
        val o = LedgerOverview.build(listOf(row(now, km = 0.0)), SummaryPeriod.MONTH, now, null)
        assertNull(o.costPerKm)
        assertNull(o.bars.single().costPerKm)
    }
}
