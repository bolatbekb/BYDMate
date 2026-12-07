package com.bydmate.app.fork.metrics

import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.ui.dashboard.DashboardUiState

/** fork (bricks): everything a metric can be read from, at one moment. */
data class MetricInputs(
    val state: DashboardUiState,
    val live: DiParsData?,
    val tripKm: Double?,
    val tripKwh: Double?,
    val sessionStartedAt: Long?,
    val nowMs: Long,
    val extras: MetricExtras = MetricExtras(),
    /** Litres per 100 km of the trip under way ([FuelTripBaseline]). */
    val fuelTripL100: Double? = null,
)
