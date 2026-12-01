package com.bydmate.app.fork.bricks

import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.ui.dashboard.DashboardUiState

/** fork (bricks): everything a metric can be read from, at one moment. */
data class BrickInputs(
    val state: DashboardUiState,
    val live: DiParsData?,
    val tripKm: Double?,
    val tripKwh: Double?,
    val sessionStartedAt: Long?,
    val nowMs: Long,
    val extras: BrickExtras = BrickExtras(),
)
