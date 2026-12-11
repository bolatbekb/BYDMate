package com.bydmate.app.fork.trips

import android.content.Context
import com.bydmate.app.fork.ledger.data.LedgerRepository
import com.bydmate.app.fork.range.RangeLive
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The tank size for the trip log's forecasts. The home sets [RangeLive.tankL] from the fuel ledger when it opens; after
 * a process restart the trip log needs it before that (4.7.1.9 dropped the old warm-up, and the comparison then wrote
 * A = B = the car for petrol). The same ledger value, read once; nothing is stored twice. fork-local.
 */
internal object TankWarm {
    /** Fills an empty [RangeLive.tankL] from [read]; a known value is kept, a failed read leaves it empty. */
    suspend fun warm(read: suspend () -> Double?) {
        if (RangeLive.tankL != null) return
        val litres = runCatching { read() }.getOrNull() ?: return
        if (RangeLive.tankL == null) RangeLive.tankL = litres
    }

    /** Starts [warm] off the main thread with the app's ledger. */
    fun start(context: Context) {
        if (RangeLive.tankL != null) return
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            warm { EntryPointAccessors.fromApplication(app, TankWarmEntryPoint::class.java).ledger().tankCapacityL() }
        }
    }
}

/** The trip tracker is not a Hilt class: it reaches the fuel ledger through this. fork-local. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface TankWarmEntryPoint {
    fun ledger(): LedgerRepository
}
