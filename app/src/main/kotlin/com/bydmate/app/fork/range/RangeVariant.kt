package com.bydmate.app.fork.range

/**
 * Which consumption the home forecasts use: A = litres per engine km (the EWMA), B = the energy balance,
 * C = the car's own recent 50-km consumption mixed into A's history ([RecentBlend]).
 * Chosen in «Мой автомобиль»; A by default. Fork-owned.
 */
enum class RangeVariant {
    A, B, C;

    companion object {
        fun parse(raw: String?): RangeVariant = entries.firstOrNull { it.name == raw } ?: A
    }
}

/**
 * The history part of the chosen variant: its litres per km and confidence in [ConsumptionModel.lPerKm]. C's
 * history is A's; the car's recent consumption is mixed in on top by [RecentBlend.forHome].
 */
fun ConsumptionModel.forVariant(v: RangeVariant): ConsumptionModel = when (v) {
    RangeVariant.A, RangeVariant.C -> this
    RangeVariant.B -> copy(lPerKm = lPerKmB, iceKmSeen = iceKmSeenB)
}

/** The producer's one step: fold the trips (oldest→newest) and pick the variant every consumer gets. */
object RangeProducer {
    /** [raw] = both variants (what is stored), [shown] = what every consumer gets. */
    data class Output(val raw: ConsumptionModel, val shown: ConsumptionModel)

    fun produce(trips: List<TripConsumption>, capacityKwh: Double?, variant: RangeVariant): Output {
        val raw = RangeEstimator.fromTrips(trips, capacityKwh)
        return Output(raw, raw.forVariant(variant))
    }

    fun model(trips: List<TripConsumption>, capacityKwh: Double?, variant: RangeVariant): ConsumptionModel =
        produce(trips, capacityKwh, variant).shown
}

/**
 * The battery capacity Variant B uses, the same in the home, the «Мой автомобиль» table and the trip log: the
 * «Мой автомобиль» value when it is set (a positive number), else unknown. Not the app's 72.9 default, and not
 * the live reading's capacity — on this head unit that is the same setting with the same default filled in.
 */
object RangeCapacity {
    fun resolve(settingRaw: String?): Double? =
        settingRaw?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
}

/**
 * The process-wide last raw model (both variants) and battery reserve, for the trip log's forecast lines; set by
 * the producer. Best-effort: null until the home has run in this process.
 */
object RangeLive {
    @Volatile var raw: ConsumptionModel? = null
    @Volatile var reservePct: Int = DEFAULT_RESERVE_PCT

    /** The raw «Мой автомобиль» battery setting as last observed (null = unset or not read yet). */
    @Volatile var capacitySetting: String? = null

    /** The tank size from the fuel ledger, litres, as last read (null = unset or not read yet). */
    @Volatile var tankL: Double? = null

    const val DEFAULT_RESERVE_PCT = 18
}
