package com.bydmate.app.fork.fidprobe

import com.bydmate.app.data.nativestack.FidProbe
import com.bydmate.app.data.nativestack.VehicleKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * fork: holds the resolved addresses of the frontier signals and keeps resolving until each is found. Not one-shot:
 * a background loop re-probes the signals that are not yet [Resolution.Accepted] with a backoff (never permanently
 * gives up — a subsystem absent at a cold-start probe, e.g. the _DM40 motor frame on a parked car, is picked up once
 * it starts answering while driving). It also re-probes when the vehicle kind is confirmed (UNKNOWN → EV/PHEV), and
 * demotes an already-accepted signal whose candidate is no longer eligible for the confirmed kind. Only
 * [Resolution.Accepted] results are cached (per firmware); Unsupported/Pending are re-probed next time. A dead
 * transport (all reads null) never overwrites state. Parameters are testable; the Hilt provider builds them.
 */
@Suppress("LongParameterList") // why: testable seams (cache/probe/kindFlow/autoType/clock/scope/resolver) the Hilt provider wires
class FrontierResolverManager(
    private val cache: FrontierCache,
    private val probe: FidProbe,
    private val kindFlow: StateFlow<VehicleKind>,
    private val autoType: suspend () -> Int?,
    private val fingerprint: String,
    private val version: Int,
    private val scope: CoroutineScope,
    private val resolver: FrontierResolver = FrontierResolver(),
    autoStart: Boolean = true,
) {
    private val lock = Mutex()

    private val _resolved = MutableStateFlow(allPending())
    val resolved: StateFlow<Map<FrontierSignal, Resolution>> = _resolved.asStateFlow()

    init {
        if (autoStart) {
            seedFromCache()
            scope.launch { resolveLoop() }
            // Re-probe when the vehicle kind is confirmed (UNKNOWN → EV/PHEV): eligibility may change.
            scope.launch { kindFlow.drop(1).distinctUntilChanged().collect { runProbe() } }
        }
    }

    fun resolution(id: FrontierSignal): Resolution = _resolved.value[id] ?: Resolution.Pending

    fun accepted(id: FrontierSignal): Boolean = resolution(id) is Resolution.Accepted

    fun acceptedFlow(id: FrontierSignal): Flow<Boolean> =
        resolved.map { it[id] is Resolution.Accepted }.distinctUntilChanged()

    /** One-shot resolve for external callers/tests: seed from cache, then one probe pass. */
    suspend fun ensureResolved() {
        seedFromCache()
        runProbe()
    }

    /** «Переопросить»: forget everything and probe fresh (ignores the cache seed). */
    suspend fun reprobe() {
        _resolved.value = allPending()
        runProbe()
    }

    private fun seedFromCache() {
        if (_resolved.value.values.any { it is Resolution.Accepted }) return
        cache.load(fingerprint, version)?.let { loaded -> _resolved.value = withDefaults(loaded) }
    }

    private suspend fun resolveLoop() {
        var delayMs = FIRST_RETRY_MS
        while (scope.isActive) {
            runProbe()
            if (_resolved.value.values.all { it is Resolution.Accepted }) return
            delay(delayMs)
            delayMs = (delayMs * 2).coerceAtMost(MAX_RETRY_MS)
        }
    }

    private suspend fun runProbe() = lock.withLock {
        val kind = kindFlow.value
        val toProbe = FrontierRegistry.specs.map { it.id }
            .filter { _resolved.value[it] !is Resolution.Accepted }
            .toSet()
        val outcome = resolver.resolve(kind, autoType(), probe, only = toProbe)
        if (outcome.transportDead) return@withLock // unreliable: keep current state, retry later
        val current = _resolved.value
        _resolved.value = FrontierRegistry.specs.associate { spec ->
            val id = spec.id
            val cur = current[id]
            val next = when {
                cur is Resolution.Accepted && FrontierRegistry.candidateEligible(cur.candidate, kind) -> cur
                cur is Resolution.Accepted -> Resolution.Unsupported // kind confirmed → candidate no longer eligible
                else -> outcome.resolved[id] ?: cur ?: Resolution.Pending
            }
            id to next
        }
        cache.save(_resolved.value, fingerprint, version) // persists only Accepted
    }

    private fun allPending(): Map<FrontierSignal, Resolution> =
        FrontierRegistry.specs.associate { it.id to (Resolution.Pending as Resolution) }

    private fun withDefaults(loaded: Map<FrontierSignal, Resolution>): Map<FrontierSignal, Resolution> =
        FrontierRegistry.specs.associate { it.id to (loaded[it.id] ?: Resolution.Pending) }

    companion object {
        private const val FIRST_RETRY_MS = 30_000L
        private const val MAX_RETRY_MS = 600_000L // 10 min cap; keeps retrying while any signal is unresolved
    }
}
