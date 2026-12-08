package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RangeCompareTest {
    @Test fun divergenceKmAndPercent() {
        val d = RangeCompare.delta(RealRange(36, 458, 494), RealRange(78, 938, 1016))
        assertEquals(RangeDelta(-42, -480, -522, -51), d)
        assertEquals(RangeDelta(-42, -298, -340, -33), RangeCompare.delta(RealRange(36, 640, 676), RealRange(78, 938, 1016)))
    }

    @Test fun betweenAAndB() {
        val d = RangeCompare.delta(RealRange(36, 640, 676), RealRange(36, 458, 494))
        assertEquals(0, d.evKm)
        assertEquals(182, d.fuelKm)
        assertEquals(182, d.totalKm)
    }

    @Test fun unknownStaysUnknown() {
        val d = RangeCompare.delta(RealRange(36, null, 36), RealRange(null, 900, 900))
        assertNull(d.evKm)
        assertNull(d.fuelKm)
        assertEquals(-864, d.totalKm)
        assertNull(RangeCompare.delta(RealRange(10, null, 10), RealRange(0, null, 0)).pct)
    }

    @Test fun carRow() {
        assertEquals(RealRange(78, 938, 1016), RangeCompare.car(78, 938))
        assertEquals(RealRange(78, null, 78), RangeCompare.car(78, null))
        assertEquals(RealRange(null, null, null), RangeCompare.car(null, null))
    }

    @Test fun computeRunsBothVariants() {
        val raw = ConsumptionModel(
            kwhPerKm = 0.2, lPerKm = 0.10, evKmSeen = 1000.0, iceKmSeen = 1000.0, lPerKmB = 0.05, iceKmSeenB = 1000.0,
        )
        val c = RangeCompare.compute(raw, soc = 50, fuelPercent = 50, capacityKwh = 40.0, tankL = 60.0, carEvKm = 200, carFuelKm = 1000, floorSoc = 0)
        assertEquals(RealRange(100, 300, 400), c.a)
        assertEquals(RealRange(100, 600, 700), c.b)
        assertEquals(RealRange(200, 1000, 1200), c.car)
        assertEquals(RangeDelta(-100, -700, -800, -67), c.aVsCar) // каждый вариант — против машины
        assertEquals(RangeDelta(-100, -400, -500, -42), c.bVsCar)
        assertEquals(c.a, c.c) // машина не дала расход за 50 км — «В» считается как А
        assertEquals(c.aVsCar, c.cVsCar)
    }

    private val history = ConsumptionModel(kwhPerKm = 0.2, lPerKm = 0.10, evKmSeen = 1000.0, iceKmSeen = 1000.0)

    private fun withRecent(recent: RecentConsumption, share: Double) = RangeCompare.compute(
        history.copy(engineShare50 = share), soc = 50, fuelPercent = 50, capacityKwh = 40.0, tankL = 60.0, carEvKm = 200,
        carFuelKm = 1000, floorSoc = 0, recent = recent,
    )

    @Test fun variantCMixesTheCarsRecentFuelIntoAsHistoryAndLeavesAAlone() {
        // последние 50 км — всё с двигателем: бензин 0.7·0.12 + 0.3·0.10 = 0.114 → 30 / 0.114 = 263; электро — история
        val c = withRecent(RecentConsumption(electricKwh100 = 25.0, fuelL100 = 12.0), share = 1.0)
        assertEquals(RealRange(100, 263, 363), c.c)
        assertEquals(RealRange(100, 300, 400), c.a) // А — чистая история
        assertEquals(RangeDelta(-100, -737, -837, -70), c.cVsCar)
    }

    @Test fun variantCTakesTheElectricOnlyAfterAnElectricFiftyKm() {
        // последние 50 км — без двигателя: электро 0.7·0.25 + 0.3·0.2 = 0.235 → 20 / 0.235 = 85; бензин — как в А
        val c = withRecent(RecentConsumption(electricKwh100 = 25.0, fuelL100 = 12.0), share = 0.0)
        assertEquals(RealRange(85, 300, 385), c.c)
    }

    @Test fun tripLogFields() {
        val c = RangeComparison(RealRange(36, 458, 494), RealRange(36, null, 36), RealRange(78, 938, 1016))
        val line = RangeCompare.logFields("start", c).joinToString(" ") { (k, v) -> "$k=${v ?: "-"}" }
        assertEquals(
            "at=start A ev=36 fuel=458 total=494 | B ev=36 fuel=- total=36 | car ev=78 fuel=938 total=1016",
            line,
        )
    }
}
