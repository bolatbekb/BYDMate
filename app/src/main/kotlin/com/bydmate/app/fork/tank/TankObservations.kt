package com.bydmate.app.fork.tank

import com.bydmate.app.fork.ledger.data.RefuelEntity
import com.bydmate.app.fork.ledger.data.TripTankEntity
import com.bydmate.bricks.TankObs
import kotlin.math.abs

/** A petrol trip measured by the car's own fuel counter. */
const val TRIP_WEIGHT = 1.0

/** A refuel measured by the receipt: more exact than the counter. */
const val REFUEL_WEIGHT = 3.0

/**
 * Tank curve observations: «between A % and B % there are N litres».
 *
 * Trip (weight 1): both edges (tank % and fuel counter) recorded, % fell (`pctStart > pctEnd`) and the counter
 * rose (`fuelTotalEnd − fuelTotalStart > 0` = litres). A half row left by a restart is dropped; a % that rose
 * means a refuel mid-trip and is dropped too.
 *
 * Refuel (weight 3): `status == "confirmed"`, both tank % with `after > before`, litres > 0. «Confirmed» is
 * the field that tells a receipt from the watcher's estimate: the watcher only ever writes `draft` rows (the
 * linear estimate goes into their `liters`), and confirming a draft goes through the refuel editor, which
 * opens a draft with an empty litres field (the estimate is a hint only) and saves two of litres / total /
 * price typed by the owner — so a confirmed row's litres come from the owner or the receipt.
 *
 * Only observations after [sinceMs] (the curve's reset): a trip by its start, a refuel by its date.
 *
 * Glitches are dropped, rows already recorded included: a tank % outside 1..100 (the car sends a stray 0),
 * and litres outside 0.33×–3× of the linear `|Δ%| × [tankL] / 100` — no real tank shape is that far off.
 */
fun tankObservations(
    trips: List<TripTankEntity>,
    refuels: List<RefuelEntity>,
    sinceMs: Long,
    tankL: Double,
): List<TankObs> =
    (
        trips.filter { it.tripStartTs > sinceMs }.mapNotNull(::tripObs) +
            refuels.filter { it.date > sinceMs && it.status == STATUS_CONFIRMED }.mapNotNull(::refuelObs)
        ).filter { plausible(it, tankL) }

private fun plausible(o: TankObs, tankL: Double): Boolean {
    if (o.fromPct !in VALID_PCT || o.toPct !in VALID_PCT) return false
    val linear = abs(o.fromPct - o.toPct) * tankL / 100.0
    return o.litres >= MIN_LINEAR_SHARE * linear && o.litres <= MAX_LINEAR_SHARE * linear
}

private fun tripObs(t: TripTankEntity): TankObs? {
    val from = t.pctStart ?: return null
    val to = t.pctEnd ?: return null
    val litres = (t.fuelTotalEnd ?: return null) - (t.fuelTotalStart ?: return null)
    return if (from > to && litres > 0.0) TankObs(from, to, litres, TRIP_WEIGHT) else null
}

private fun refuelObs(r: RefuelEntity): TankObs? {
    val before = r.tankPercentBefore ?: return null
    val after = r.tankPercentAfter ?: return null
    return if (after > before && r.liters > 0.0) TankObs(before, after, r.liters, REFUEL_WEIGHT) else null
}

private const val STATUS_CONFIRMED = "confirmed"
private val VALID_PCT = 1..100
private const val MIN_LINEAR_SHARE = 0.33
private const val MAX_LINEAR_SHARE = 3.0
