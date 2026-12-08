package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentBlendTest {

    @Test fun rateMixesTowardTheRecent() {
        assertEquals(0.7 * 0.30 + 0.3 * 0.20, RecentBlend.rate(learned = 0.20, recent = 0.30)!!, 1e-12)
    }

    @Test fun rateFallsBackToTheKnownSide() {
        assertEquals(0.30, RecentBlend.rate(learned = null, recent = 0.30)!!, 1e-12)
        assertEquals(0.20, RecentBlend.rate(learned = 0.20, recent = null)!!, 1e-12)
        assertNull(RecentBlend.rate(learned = null, recent = null))
    }

    @Test fun onlyVariantCMixesTheRecentInOnTheHome() {
        val m = ConsumptionModel(kwhPerKm = 0.22, lPerKm = 0.07, evKmSeen = 120.0, iceKmSeen = 40.0)
        val recent = RecentConsumption(electricKwh100 = 30.5, fuelL100 = 9.0)
        assertEquals(m, RecentBlend.forHome(m, recent, RangeVariant.A)) // А и Б — чистая история
        assertEquals(m, RecentBlend.forHome(m, recent, RangeVariant.B))
        assertEquals(RecentBlend.apply(m, recent), RecentBlend.forHome(m, recent, RangeVariant.C))
    }

    @Test fun noRecentLeavesTheModelExactlyAsItWas() {
        val m = ConsumptionModel(kwhPerKm = 0.22, lPerKm = 0.07, evKmSeen = 120.0, iceKmSeen = 40.0)
        assertEquals(m, RecentBlend.apply(m, RecentConsumption.NONE))
    }

    @Test fun zeroRecentIsIgnored() {
        val m = ConsumptionModel(kwhPerKm = 0.22, lPerKm = 0.07, evKmSeen = 120.0, iceKmSeen = 40.0)
        assertEquals(m, RecentBlend.apply(m, RecentConsumption(electricKwh100 = 0.0, fuelL100 = 0.0)))
    }

    @Test fun recentOnAFreshCarSetsTheRateAndFullConfidence() {
        val m = RecentBlend.apply(ConsumptionModel(), RecentConsumption(electricKwh100 = 30.5, fuelL100 = 9.0))
        assertEquals(0.305, m.kwhPerKm!!, 1e-12)
        assertEquals(0.09, m.lPerKm!!, 1e-12)
        assertEquals(RealRangePredictor.FULL_CONFIDENCE_KM, m.evKmSeen, 0.0)
        assertEquals(RealRangePredictor.FULL_CONFIDENCE_KM, m.iceKmSeen, 0.0)
    }

    /** Цифры как у живого L8: машина 86 + 1052 км; по её же недавнему расходу и нашей ёмкости — ~57 + ~647. */
    private fun forecast(recent: RecentConsumption) = RealRangePredictor.compute(
        model = RecentBlend.apply(ConsumptionModel(), recent),
        soc = 75, fuelPercent = 97, capacityKwh = 31.8, tankL = 60.0,
        carEvKm = 86, carFuelKm = 1052, floorSoc = 20,
    )

    @Test fun recentGivesAnHonestRangeBelowTheCars() {
        val r = forecast(RecentConsumption(electricKwh100 = 30.5, fuelL100 = 9.0))
        assertEquals(57, r.evKm)   // (75−20)% × 31.8 / 0.305
        assertEquals(647, r.fuelKm) // 97% × 60 / 0.09
        assertTrue(r.evKm!! <= 86 && r.fuelKm!! <= 1052)
    }

    @Test fun withoutRecentAFreshCarKeepsTheCarsNumbers() {
        val r = forecast(RecentConsumption.NONE)
        assertEquals(86, r.evKm)
        assertEquals(1052, r.fuelKm)
    }

    @Test fun anOptimisticRecentNeverLiftsTheRangeAboveTheCar() {
        val r = forecast(RecentConsumption(electricKwh100 = 5.0, fuelL100 = 1.0)) // нереально низкий расход
        assertEquals(86, r.evKm)
        assertEquals(1052, r.fuelKm)
    }
}
