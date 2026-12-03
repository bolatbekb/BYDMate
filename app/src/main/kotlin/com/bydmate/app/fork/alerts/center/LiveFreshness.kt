package com.bydmate.app.fork.alerts.center

import com.bydmate.app.service.TrackingService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** True when a live reading exists (0 = never) and is younger than [maxAgeMs]. fork-local. */
fun liveFresh(lastDataAtMs: () -> Long, now: () -> Long, maxAgeMs: Long = 10_000): Boolean {
    val at = lastDataAtMs()
    return at != 0L && now() - at < maxAgeMs
}

/** Freshness of the car's live stream, re-evaluated every [tickMs]; emits on change only. */
fun freshFlow(tickMs: Long = 3_000): Flow<Boolean> = flow {
    while (true) {
        emit(liveFresh({ TrackingService.lastDataAtMs }, System::currentTimeMillis))
        delay(tickMs)
    }
}.distinctUntilChanged()
