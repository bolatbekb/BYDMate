package com.bydmate.app.fork.tank

import android.util.Log
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.fork.ledger.data.TripTankDao
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tank % at both parked edges of a petrol trip (PHEV): the tick the trip opens and the same end
 * edge tick the fuel counter uses. Feeds the %→litres tank curve. An EV (fuel % 255 or null)
 * records nothing; old trips have no row and are never backfilled. A 0 % edge is the car's glitch (the
 * refuel detector takes 1..100 only too) and is not recorded either.
 *
 * Called from the author's TripRecorder: a failure is logged here and never reaches the trip.
 */
@Singleton
class TripTankRecorder @Inject constructor(private val dao: TripTankDao) {

    suspend fun onOpen(startTs: Long, d: DiParsData) {
        val pct = d.fuelPercent?.takeIf { it in VALID_PCT } ?: return
        guarded("open") { dao.upsertStart(startTs, pct, d.fuelTotalL) }
    }

    suspend fun onClose(startTs: Long, endEdge: DiParsData) {
        val pct = endEdge.fuelPercent?.takeIf { it in VALID_PCT } ?: return
        // A trip opened without a tank % has no row: the UPDATE then changes nothing.
        guarded("close") { dao.setEnd(startTs, pct, endEdge.fuelTotalL) }
    }

    @Suppress("TooGenericExceptionCaught") // why: any DB failure is logged; trip recording must go on
    private suspend fun guarded(edge: String, write: suspend () -> Unit) {
        try {
            write()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "trip tank $edge edge not saved", e)
        }
    }

    private companion object {
        const val TAG = "TripTankRecorder"
        val VALID_PCT = 1..100
    }
}
