package com.bydmate.app.ui.home.bricks

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import com.bydmate.app.fork.alerts.center.AlertsStatus
import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.bricks.NavInfo
import com.bydmate.bricks.TripLite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * What the thematic bricks read besides metric values (Ruling 16): the navigator's guidance, the active
 * alerts, the trips of the week and the currency. All flows are cold; a brick collects only what its size
 * draws, so nothing runs for a page that shows none of them.
 */
class BrickData(
    val nav: Flow<NavInfo?> = flowOf(null),
    val alerts: Flow<List<Alert>> = flowOf(emptyList()),
    val alertsStatus: Flow<AlertsStatus> = flowOf(AlertsStatus.Loading), // fork: center status
    val weekTrips: Flow<List<TripLite>> = flowOf(emptyList()),
    val currency: Flow<String> = flowOf(""),
)

/** The home's [BrickData]; null (catalog previews, templates) draws the idle state. */
internal val LocalBrickData: ProvidableCompositionLocal<BrickData?> = staticCompositionLocalOf { null }
