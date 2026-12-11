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
 * Trips (weight 1), glued (2026-12-11): consecutive trips with both edges (tank % and fuel counter) chain while the
 * next one starts where the last one ended — the counter within [LINK_FUEL_L], the % not risen by more than
 * [LINK_PCT] — and no refuel lies between them; an EV trip (nothing spent) is a plain link. A chain is cut into spans
 * of at least [SPAN_PCT] %: the gauge steps in whole %, so a long span is exact, and several spans keep the curve's
 * shape. A span counts when its % fell and its counter rose (litres). A half row left by a restart, a % that rose in a
 * trip (a refuel mid-trip), a counter gap or a refuel between trips breaks the chain.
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
        tripSpans(trips.filter { it.tripStartTs > sinceMs }, refuels.map { it.date }) +
            refuels.filter { it.date > sinceMs && it.status == STATUS_CONFIRMED }.mapNotNull(::refuelObs)
        ).filter { plausible(it, tankL) }

private fun plausible(o: TankObs, tankL: Double): Boolean {
    if (o.fromPct !in VALID_PCT || o.toPct !in VALID_PCT) return false
    val linear = abs(o.fromPct - o.toPct) * tankL / 100.0
    return o.litres >= MIN_LINEAR_SHARE * linear && o.litres <= MAX_LINEAR_SHARE * linear
}

/** A trip with both edges, as read for gluing; null for a half row. */
private class Edges(val ts: Long, val pctFrom: Int, val pctTo: Int, val fuelFrom: Double, val fuelTo: Double)

private fun edges(t: TripTankEntity): Edges? {
    val from = t.pctStart ?: return null
    val to = t.pctEnd ?: return null
    return Edges(t.tripStartTs, from, to, t.fuelTotalStart ?: return null, t.fuelTotalEnd ?: return null)
}

/** The glued spans of [trips] (any order); a refuel dated in [refuelDates] between two trips breaks their chain. */
private fun tripSpans(trips: List<TripTankEntity>, refuelDates: List<Long>): List<TankObs> {
    val out = mutableListOf<TankObs>()
    var span: Edges? = null // the open span: its first trip's start edges and the last linked trip's end edges
    for (t in trips.sortedBy { it.tripStartTs }) {
        val e = edges(t)?.takeIf { it.pctTo <= it.pctFrom } // a half row or a refuel mid-trip links nothing
        val s = span
        span = when {
            e == null -> null.also { s?.let(::spanObs)?.let(out::add) }
            s != null && links(s, e, refuelDates) -> Edges(s.ts, s.pctFrom, e.pctTo, s.fuelFrom, e.fuelTo)
            else -> e.also { s?.let(::spanObs)?.let(out::add) }
        }?.let { cut(it, out) }
    }
    span?.let(::spanObs)?.let(out::add)
    return out
}

/** A span that fell [SPAN_PCT] or more goes into [out]; the next span starts where it ended. */
private fun cut(s: Edges, out: MutableList<TankObs>): Edges {
    if (s.pctFrom - s.pctTo < SPAN_PCT) return s
    spanObs(s)?.let(out::add)
    return Edges(s.ts, s.pctTo, s.pctTo, s.fuelTo, s.fuelTo)
}

/** Whether [next] starts where the open [span] ended, with no refuel between them. */
private fun links(span: Edges, next: Edges, refuelDates: List<Long>): Boolean =
    abs(next.fuelFrom - span.fuelTo) <= LINK_FUEL_L &&
        next.pctFrom <= span.pctTo + LINK_PCT &&
        refuelDates.none { it > span.ts && it < next.ts }

private fun spanObs(s: Edges): TankObs? {
    val litres = s.fuelTo - s.fuelFrom
    return if (s.pctFrom > s.pctTo && litres > 0.0) TankObs(s.pctFrom, s.pctTo, litres, TRIP_WEIGHT) else null
}

private fun refuelObs(r: RefuelEntity): TankObs? {
    val before = r.tankPercentBefore ?: return null
    val after = r.tankPercentAfter ?: return null
    return if (after > before && r.liters > 0.0) TankObs(before, after, r.liters, REFUEL_WEIGHT) else null
}

private const val STATUS_CONFIRMED = "confirmed"

/** Litres the counter may differ by between one trip's end and the next one's start and still link (rounding). */
private const val LINK_FUEL_L = 0.3

/** Tank % the next trip may start above the last one's end and still link (the gauge's jitter while parked). */
private const val LINK_PCT = 1

/** A glued span closes once its % fell this much: exact enough, and the curve keeps its shape over several spans. */
private const val SPAN_PCT = 5
private val VALID_PCT = 1..100
private const val MIN_LINEAR_SHARE = 0.33
private const val MAX_LINEAR_SHARE = 3.0
