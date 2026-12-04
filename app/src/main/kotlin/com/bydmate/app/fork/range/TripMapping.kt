package com.bydmate.app.fork.range

import com.bydmate.app.data.local.entity.TripEntity

/** The consumption inputs the estimator needs, read straight off a persisted trip row. */
fun TripEntity.toConsumption(): TripConsumption =
    TripConsumption(
        distanceKm = distanceKm,
        kwhConsumed = kwhConsumed,
        fuelLiters = fuelLiters,
        hevKm = hevKm,
        socStart = socStart,
        socEnd = socEnd,
    )
