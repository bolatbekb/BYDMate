package com.bydmate.app.fork.range

/**
 * Variant B of the fuel consumption — the energy balance. The engine both drives the car and charges the pack, so
 * the litres of a trip are spread over the km driven plus the km the battery gained (or minus the km it gave):
 * `kmFuel = distance + ΔE / kEv`, ΔE = (socEnd − socStart) % of the capacity. Every new-format trip that burned
 * fuel counts; parked engine heating adds litres with ~0 km (the real winter cost).
 * Pure, fork-owned.
 */
object EnergyBalance {
    /** Going back from the newest trip until this many km on fuel are summed. */
    const val WINDOW_KM = 400.0

    /**
     * Only trips that burned at least this much fuel count: an EV-only trip adds ≈0 km but its whole-% SOC noise
     * (with the per-trip clamp) could only add km. Parked heating (litres at ~0 km) still counts.
     */
    const val MIN_FUEL_L = 0.05

    /** [lPerKm] null = unknown; [kmFuel] = the km on fuel behind it (its confidence). */
    data class Result(val lPerKm: Double?, val kmFuel: Double)

    private val UNKNOWN = Result(null, 0.0)

    /** One trip's km on fuel (≥ 0), or null when the trip lacks a needed field. */
    fun kmFuel(t: TripConsumption, capacityKwh: Double, kEv: Double): Double? {
        val km = t.distanceKm ?: return null
        val socStart = t.socStart ?: return null
        val socEnd = t.socEnd ?: return null
        if (t.fuelLiters == null || t.hevKm == null) return null
        val deltaKwh = (socEnd - socStart) / 100.0 * capacityKwh
        return (km + deltaKwh / kEv).coerceAtLeast(0.0)
    }

    /** From [trips] oldest→newest: ΣL / Σ kmFuel over the newest trips up to [WINDOW_KM]; implausible → null. */
    fun estimate(trips: List<TripConsumption>, capacityKwh: Double?, kEv: Double?): Result {
        if (!positive(kEv) || !positive(capacityKwh)) return UNKNOWN
        var litres = 0.0
        var kmFuel = 0.0
        for ((l, km) in samples(trips.asReversed(), capacityKwh!!, kEv!!)) {
            if (kmFuel >= WINDOW_KM) break
            litres += l
            kmFuel += km
        }
        val lPerKm = if (kmFuel > 0.0) (litres / kmFuel).takeIf { it in RangeEstimator.L_PER_KM } else null
        return Result(lPerKm, kmFuel)
    }

    /** (litres, km on fuel) of every usable trip, lazily in the given order. */
    private fun samples(trips: List<TripConsumption>, capacityKwh: Double, kEv: Double): Sequence<Pair<Double, Double>> =
        trips.asSequence().mapNotNull { t ->
            val l = t.fuelLiters?.takeIf { it.isFinite() && it >= MIN_FUEL_L }
            val km = kmFuel(t, capacityKwh, kEv)?.takeIf { it.isFinite() }
            if (l != null && km != null) l to km else null
        }

    private fun positive(v: Double?): Boolean = v != null && v.isFinite() && v > 0.0
}
