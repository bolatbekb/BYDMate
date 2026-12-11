package com.bydmate.app.fork.tank.ui

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.bydmate.app.R
import com.bydmate.app.fork.ledger.data.TripTankEntity
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * «Бак 64% → 51%» for the trip details as (label, value), or null until the trip's tank row is loaded and
 * whenever it lacks either edge. The lookup runs on [Dispatchers.IO]; the dialog is never held up. fork-local.
 */
@Composable
fun tripTankRow(tripStartTs: Long): Pair<String, String>? {
    val ctx = LocalContext.current.applicationContext
    var row by remember(tripStartTs) { mutableStateOf<TripTankEntity?>(null) }
    LaunchedEffect(tripStartTs) { row = loadTripTank(ctx, tripStartTs) }
    val (start, end) = tankEdges(row) ?: return null
    return tankRowParts(stringResource(R.string.tank_trip_row), start, end)
}

private suspend fun loadTripTank(ctx: Context, startTs: Long): TripTankEntity? = withContext(Dispatchers.IO) {
    try {
        EntryPointAccessors.fromApplication(ctx, TripTankEntryPoint::class.java).tripTankDao()
            .near(startTs, startTs - NEAR_MS, startTs + NEAR_MS)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        Log.w("TripTankRow", "tank row lookup failed: ${e.message}")
        null
    }
}

/** The trip's tank % at both edges, or null when the row is missing or either edge is. */
internal fun tankEdges(row: TripTankEntity?): Pair<Int, Int>? {
    val start = row?.pctStart ?: return null
    val end = row.pctEnd ?: return null
    return start to end
}

/**
 * Splits the formatted [template] («Бак %1$d%% → %2$d%%») into the label before the first number and the
 * value from it on, to match the details' «label … value» rows. Without a text before the number the
 * whole line is the label.
 */
internal fun tankRowParts(template: String, start: Int, end: Int): Pair<String, String> {
    val cut = template.indexOf("%1\$d")
    val full = String.format(Locale.ROOT, template, start, end)
    if (cut <= 0) return full to ""
    val label = template.substring(0, cut).trim()
    val value = String.format(Locale.ROOT, template.substring(cut), start, end)
    return label to value
}

/** How far the trip tracker's start may be from the author's trip start and still be that trip (2026-12-11). */
private const val NEAR_MS = 10 * 60_000L
