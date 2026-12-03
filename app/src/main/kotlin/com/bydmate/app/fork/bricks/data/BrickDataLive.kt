package com.bydmate.app.fork.bricks.data

import android.content.Context
import com.bydmate.app.data.local.entity.TripEntity
import com.bydmate.app.fork.bricks.nav.NavSource
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.app.ui.home.bricks.BrickData
import com.bydmate.bricks.TripLite
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId

/** A stored trip as the period brick reads it; `cost` already holds the fuel part on a PHEV. */
fun tripLite(t: TripEntity): TripLite = TripLite(t.startTs, t.distanceKm, t.kwhConsumed, t.fuelLiters, t.cost)

/** Local midnight six days before the day of [nowMs]: the start of the 7-day week ending today. */
internal fun weekStartMs(nowMs: Long, zone: ZoneId): Long =
    Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().minusDays(WEEK_DAYS - 1L).atStartOfDay(zone).toInstant().toEpochMilli()

/** The week's start now, then again just after every local midnight. */
private fun weekStarts(): Flow<Long> = flow {
    while (true) {
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        emit(weekStartMs(now, zone))
        val next = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        delay(next - now + MIDNIGHT_SLACK_MS)
    }
}

/**
 * The live [BrickData] (Ruling 16): the active alerts ([com.bydmate.app.fork.alerts.center.AlertCenter.active]),
 * the trips since local midnight six days ago, the dashboard's currency and the navigator's guidance
 * ([NavSource]). Nothing here is collected until a brick that draws it is on screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun bricksData(context: Context, state: Flow<DashboardUiState>): BrickData {
    val ep = EntryPointAccessors.fromApplication(context.applicationContext, BricksDataEntryPoint::class.java)
    val alerts = ep.alertCenter()
    val trips = ep.tripRepository()
    return BrickData(
        nav = NavSource.flow(context),
        alerts = alerts.active,
        alertsStatus = alerts.status, // fork: center status
        weekTrips = weekStarts().distinctUntilChanged()
            .flatMapLatest { from -> trips.getTripsByDateRange(from, Long.MAX_VALUE).map { it.map(::tripLite) } }
            .retrying("week trips", emptyList())
            .flowOn(Dispatchers.IO),
        currency = state.map { it.currencySymbol }.distinctUntilChanged(),
    )
}

private const val WEEK_DAYS = 7

/** Past midnight by this much, so the new day is surely the local date. */
private const val MIDNIGHT_SLACK_MS = 1_000L
