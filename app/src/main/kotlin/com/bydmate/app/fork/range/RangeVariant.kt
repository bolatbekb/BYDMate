package com.bydmate.app.fork.range

/**
 * Which fuel consumption the home forecasts use: A = litres per engine km (the EWMA), B = the energy balance.
 * Chosen in «Мой автомобиль»; A by default. Fork-owned.
 */
enum class RangeVariant {
    A, B;

    companion object {
        fun parse(raw: String?): RangeVariant = entries.firstOrNull { it.name == raw } ?: A
    }
}

/** The model a consumer sees: the chosen variant's litres per km and its confidence in [ConsumptionModel.lPerKm]. */
fun ConsumptionModel.forVariant(v: RangeVariant): ConsumptionModel = when (v) {
    RangeVariant.A -> this
    RangeVariant.B -> copy(lPerKm = lPerKmB, iceKmSeen = iceKmSeenB)
}

/** The producer's one step: fold the trips (oldest→newest) and pick the variant every consumer gets. */
object RangeProducer {
    fun model(trips: List<TripConsumption>, capacityKwh: Double?, variant: RangeVariant): ConsumptionModel =
        RangeEstimator.fromTrips(trips, capacityKwh).forVariant(variant)
}

/**
 * The process-wide last raw model (both variants) and battery reserve, for the trip log's forecast lines; set by
 * the producer. Best-effort: null until the home has run in this process.
 */
object RangeLive {
    @Volatile var raw: ConsumptionModel? = null
    @Volatile var reservePct: Int = DEFAULT_RESERVE_PCT

    const val DEFAULT_RESERVE_PCT = 18
}
