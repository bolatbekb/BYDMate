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

    private val history = ConsumptionModel(kwhPerKm = 0.22, lPerKm = 0.07, evKmSeen = 120.0, iceKmSeen = 40.0)

    @Test fun onlyVariantCMixesTheRecentInOnTheHome() {
        val m = history.copy(engineShare50 = 1.0)
        val recent = RecentConsumption(electricKwh100 = 30.5, fuelL100 = 9.0)
        assertEquals(m, RecentBlend.forHome(m, recent, RangeVariant.A)) // А и Б — чистая история
        assertEquals(m, RecentBlend.forHome(m, recent, RangeVariant.B))
        assertEquals(RecentBlend.apply(m, recent), RecentBlend.forHome(m, recent, RangeVariant.C))
    }

    @Test fun noRecentLeavesTheModelExactlyAsItWas() {
        assertEquals(history, RecentBlend.apply(history.copy(engineShare50 = 0.5), RecentConsumption.NONE).copy(engineShare50 = null))
    }

    @Test fun zeroRecentIsIgnored() {
        val m = history.copy(engineShare50 = 0.0)
        assertEquals(m, RecentBlend.apply(m, RecentConsumption(electricKwh100 = 0.0, fuelL100 = 0.0)))
    }

    /** Машина считает электро за 50 км нетто на весь пробег: минус = двигатель зарядил батарею, это не расход. */
    @Test fun negativeElectricIsNeverUsed() {
        val m = history.copy(engineShare50 = 0.0)
        assertEquals(m, RecentBlend.apply(m, RecentConsumption(electricKwh100 = -5.8, fuelL100 = null)))
    }

    /** Электро годится только если последние 50 км шли почти без двигателя (иначе в нём зарядка от двигателя). */
    @Test fun electricOnlyWhenTheLast50kmWereNearlyAllElectric() {
        val recent = RecentConsumption(electricKwh100 = 30.5, fuelL100 = null)
        assertEquals(0.22, RecentBlend.apply(history.copy(engineShare50 = 0.3), recent).kwhPerKm!!, 1e-12)
        assertEquals(0.22, RecentBlend.apply(history, recent).kwhPerKm!!, 1e-12) // доля неизвестна
        assertEquals(0.7 * 0.305 + 0.3 * 0.22, RecentBlend.apply(history.copy(engineShare50 = 0.05), recent).kwhPerKm!!, 1e-12)
    }

    /** Бензин за 50 км машина делит на весь пробег; на км с двигателем — делим на долю двигателя. */
    @Test fun fuelIsSpreadOverTheEngineKm() {
        val m = RecentBlend.apply(history.copy(engineShare50 = 0.8), RecentConsumption(electricKwh100 = null, fuelL100 = 9.0))
        assertEquals(0.7 * (0.09 / 0.8) + 0.3 * 0.07, m.lPerKm!!, 1e-12)
        assertEquals(RealRangePredictor.FULL_CONFIDENCE_KM, m.iceKmSeen, 0.0)
    }

    @Test fun fuelNeedsEnoughEngineKm() {
        val recent = RecentConsumption(electricKwh100 = null, fuelL100 = 3.0)
        assertEquals(0.07, RecentBlend.apply(history.copy(engineShare50 = 0.4), recent).lPerKm!!, 1e-12)
        assertEquals(0.07, RecentBlend.apply(history, recent).lPerKm!!, 1e-12) // доля неизвестна
    }

    /**
     * Leopard 5 владельца, 2026-12-08 (скрин «Мой автомобиль» + приборка «Past 50km AEC»): история A 35,9 кВт·ч и
     * 15,6 л/100; машина за 50 км −5,8 кВт·ч и 12,4 л/100; наши последние 50,7 км — 46,6 с двигателем.
     */
    @Test fun ownersLeopard5() {
        val a = ConsumptionModel(kwhPerKm = 0.359, lPerKm = 0.156, evKmSeen = 628.0, iceKmSeen = 223.0, engineShare50 = 46.6 / 50.7)
        val c = RecentBlend.apply(a, RecentConsumption(electricKwh100 = -5.8, fuelL100 = 12.4))
        assertEquals(0.359, c.kwhPerKm!!, 1e-12) // электро — история A
        assertEquals(0.7 * (0.124 * 50.7 / 46.6) + 0.3 * 0.156, c.lPerKm!!, 1e-12) // ≈ 14,1 л/100 на км с двигателем
    }

    /** Цифры как у живого L8: машина 86 + 1052 км; по её же недавнему расходу и нашей ёмкости — ~57 + ~647. */
    private fun forecast(recent: RecentConsumption, share: Double) = RealRangePredictor.compute(
        model = RecentBlend.apply(ConsumptionModel(engineShare50 = share), recent),
        soc = 75, fuelPercent = 97, capacityKwh = 31.8, tankL = 60.0,
        carEvKm = 86, carFuelKm = 1052, floorSoc = 20,
    )

    @Test fun recentGivesAnHonestRangeBelowTheCars() {
        val ev = forecast(RecentConsumption(electricKwh100 = 30.5, fuelL100 = 9.0), share = 0.0)
        assertEquals(57, ev.evKm) // (75−20)% × 31.8 / 0.305
        val fuel = forecast(RecentConsumption(electricKwh100 = 30.5, fuelL100 = 9.0), share = 1.0)
        assertEquals(647, fuel.fuelKm) // 97% × 60 / 0.09
        assertTrue(ev.evKm!! <= 86 && fuel.fuelKm!! <= 1052)
    }

    @Test fun withoutRecentAFreshCarKeepsTheCarsNumbers() {
        val r = forecast(RecentConsumption.NONE, share = 0.5)
        assertEquals(86, r.evKm)
        assertEquals(1052, r.fuelKm)
    }

    @Test fun anOptimisticRecentNeverLiftsTheRangeAboveTheCar() {
        val r = forecast(RecentConsumption(electricKwh100 = 5.0, fuelL100 = 4.0), share = 0.0) // нереально низкий расход
        assertEquals(86, r.evKm)
        assertEquals(1052, r.fuelKm)
    }

    /** Mixed driving over the last ~50 km (owner, 2026-12-11): the car's figures fit neither EV nor fuel, C = A. */
    @Test
    fun `mixed driving is between the EV-only and the fuel shares`() {
        assertEquals(false, RecentBlend.mixed(null))
        assertEquals(false, RecentBlend.mixed(0.05))
        assertEquals(false, RecentBlend.mixed(RecentBlend.EV_ONLY_SHARE))
        assertEquals(true, RecentBlend.mixed(0.27))
        assertEquals(false, RecentBlend.mixed(RecentBlend.MIN_ENGINE_SHARE))
        assertEquals(false, RecentBlend.mixed(0.8))
    }
}
