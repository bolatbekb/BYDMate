package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Доля км с двигателем на последних ~50 км наших поездок: машина считает расход за 50 км на весь пробег, и по этой
 * доле вариант C переводит его на км с двигателем (бензин) или решает, что электро годится (почти без двигателя).
 */
class EngineShareTest {
    private fun t(km: Double, hev: Double?) = TripConsumption(km, null, null, hev)

    /** Поездки Leopard 5 (декабрь 2026, выгрузка владельца): последние 50,7 км, из них 46,6 с двигателем. */
    @Test fun newestTripsUpToFiftyKm() {
        val trips = listOf(t(100.0, 0.0), t(21.5, 20.0), t(7.6, 7.5), t(10.1, 10.0), t(11.5, 9.1)) // старые → новые
        assertEquals(46.6 / 50.7, RangeEstimator.engineShare50(trips)!!, 1e-9)
    }

    @Test fun tripsWithoutTheSplitAreSkipped() {
        val trips = listOf(t(30.0, 0.0), t(5.0, null), t(30.0, 30.0))
        assertEquals(30.0 / 60.0, RangeEstimator.engineShare50(trips)!!, 1e-9)
    }

    @Test fun tooFewKmIsUnknown() {
        assertNull(RangeEstimator.engineShare50(emptyList()))
        assertNull(RangeEstimator.engineShare50(listOf(t(10.0, 10.0), t(8.0, 0.0))))
    }

    @Test fun engineKmRoundedAboveTheTripStaysAtMostOne() {
        assertEquals(1.0, RangeEstimator.engineShare50(listOf(t(26.0, 27.0), t(24.7, 25.0)))!!, 1e-9)
    }

    @Test fun fromTripsCarriesTheShare() {
        val trips = listOf(t(25.0, 0.0), t(25.0, 25.0))
        assertEquals(0.5, RangeEstimator.fromTrips(trips).engineShare50!!, 1e-9)
    }
}
