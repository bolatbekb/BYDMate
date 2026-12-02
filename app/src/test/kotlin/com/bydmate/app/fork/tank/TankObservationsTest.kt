package com.bydmate.app.fork.tank

import com.bydmate.app.fork.ledger.data.RefuelEntity
import com.bydmate.app.fork.ledger.data.TripTankEntity
import com.bydmate.bricks.TankObs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Trip edges and confirmed refuels → tank curve observations. */
class TankObservationsTest {

    private fun trip(ts: Long, from: Int?, to: Int?, fuelFrom: Double?, fuelTo: Double?) =
        TripTankEntity(ts, from, to, fuelFrom, fuelTo)

    private fun refuel(date: Long, before: Int?, after: Int?, liters: Double, status: String = "confirmed") = RefuelEntity(
        date = date, odometerKm = 1000.0, liters = liters, totalCost = null, pricePerLiter = null,
        fullTank = false, carFuelTotalL = null, tankPercentBefore = before, tankPercentAfter = after,
        lat = null, lon = null, place = null, note = null, source = "detected", status = status, importKey = null,
    )

    private fun assertObs(expected: TankObs, actual: TankObs) {
        assertEquals(expected.fromPct, actual.fromPct)
        assertEquals(expected.toPct, actual.toPct)
        assertEquals(expected.litres, actual.litres, 1e-9)
        assertEquals(expected.weight, actual.weight, 0.0)
    }

    @Test fun tripObsFromCounters() {
        val obs = tankObservations(listOf(trip(1_000L, 64, 51, 858.0, 864.3)), emptyList(), sinceMs = 0L, tankL = TANK)
        assertEquals(1, obs.size)
        assertObs(TankObs(64, 51, 6.3, 1.0), obs[0])
    }

    @Test fun tripWithRiseIsDropped() {
        // refuelled mid-trip: % went up while the counter went up — not an observation
        val rise = trip(1_000L, 40, 70, 858.0, 860.0)
        // nothing spent on the tank % scale, or the counter went backwards / stood still
        val flat = trip(2_000L, 50, 50, 858.0, 860.0)
        val noFuel = trip(3_000L, 60, 50, 858.0, 858.0)
        val backwards = trip(4_000L, 60, 50, 858.0, 850.0)
        assertTrue(tankObservations(listOf(rise, flat, noFuel, backwards), emptyList(), 0L, tankL = TANK).isEmpty())
    }

    @Test fun refuelDraftIgnored() {
        val draft = refuel(1_000L, 20, 80, 36.0, status = "draft")
        val confirmed = refuel(2_000L, 20, 80, 38.5)
        val obs = tankObservations(emptyList(), listOf(draft, confirmed), 0L, tankL = TANK)
        assertEquals(1, obs.size)
        assertEquals(38.5, obs[0].litres, 1e-9)
    }

    @Test fun refuelWeighsThree() {
        val obs = tankObservations(emptyList(), listOf(refuel(1_000L, 20, 80, 36.0)), 0L, tankL = TANK)
        assertEquals(1, obs.size)
        assertObs(TankObs(20, 80, 36.0, 3.0), obs[0])
        // a confirmed refuel whose % did not rise, or with no litres, says nothing about the tank
        val down = refuel(2_000L, 80, 20, 36.0)
        val noLiters = refuel(3_000L, 20, 80, 0.0)
        assertTrue(tankObservations(emptyList(), listOf(down, noLiters), 0L, tankL = TANK).isEmpty())
    }

    @Test fun resetDropsOlder() {
        val trips = listOf(trip(1_000L, 64, 51, 858.0, 864.3), trip(5_000L, 51, 40, 864.3, 869.0))
        val refuels = listOf(refuel(2_000L, 20, 80, 36.0), refuel(6_000L, 30, 90, 37.0))
        val obs = tankObservations(trips, refuels, sinceMs = 3_000L, tankL = TANK)
        assertEquals(2, obs.size)
        assertObs(TankObs(51, 40, 4.7, 1.0), obs[0])
        assertObs(TankObs(30, 90, 37.0, 3.0), obs[1])
    }

    @Test fun missingEdgeDropped() {
        // a restart can leave a half row: no end edge yet, or no fuel counter at an edge
        val trips = listOf(
            trip(1_000L, 64, null, 858.0, null),
            trip(2_000L, null, 51, 858.0, 864.3),
            trip(3_000L, 64, 51, null, 864.3),
            trip(4_000L, 64, 51, 858.0, null),
        )
        val refuels = listOf(refuel(5_000L, null, 80, 36.0), refuel(6_000L, 20, null, 36.0))
        assertTrue(tankObservations(trips, refuels, 0L, tankL = TANK).isEmpty())
    }

    @Test fun zeroPercentGlitchDropped() {
        // the car sends a stray 0 % at an edge: 64 → 0 for 1.2 L would drag the curve's middle down by half
        val glitch = trip(1_000L, 64, 0, 858.0, 859.2)
        val over = trip(2_000L, 101, 80, 858.0, 870.0)
        val ok = trip(3_000L, 64, 51, 858.0, 864.3)
        val refuelFromZero = refuel(4_000L, 0, 60, 36.0)
        val obs = tankObservations(listOf(glitch, over, ok), listOf(refuelFromZero), 0L, tankL = TANK)
        assertEquals(1, obs.size)
        assertObs(TankObs(64, 51, 6.3, 1.0), obs[0])
    }

    @Test fun implausibleLitresDropped() {
        // 60 L tank: 50 → 40 % is about 6 L; 1.5 L or 20 L is not that tank's 10 %
        val tooFew = trip(1_000L, 50, 40, 858.0, 859.5)
        val tooMany = trip(2_000L, 50, 40, 858.0, 878.0)
        val refuelTooFew = refuel(3_000L, 20, 80, 9.0)
        val refuelTooMany = refuel(4_000L, 20, 30, 20.0)
        assertTrue(tankObservations(listOf(tooFew, tooMany), listOf(refuelTooFew, refuelTooMany), 0L, tankL = TANK).isEmpty())
    }

    @Test fun bottomHeavyLitresKept() {
        // a tank whose % reads low holds 0.72 × the linear litres over a span: plausible, kept
        val trip = trip(1_000L, 50, 25, 858.0, 858.0 + 0.72 * 25 * TANK / 100)
        val refuel = refuel(2_000L, 20, 80, 0.72 * 60 * TANK / 100)
        val obs = tankObservations(listOf(trip), listOf(refuel), 0L, tankL = TANK)
        assertEquals(2, obs.size)
    }

    private companion object {
        const val TANK = 60.0
    }
}
