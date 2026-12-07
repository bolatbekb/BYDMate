package com.bydmate.app.fork.weather

import android.content.Context
import com.bydmate.app.service.TrackingService
import com.bydmate.bricks.WeatherCodec
import com.bydmate.bricks.WeatherIssue
import com.bydmate.bricks.WeatherProvider
import com.bydmate.bricks.WeatherQuery
import com.bydmate.bricks.WeatherReport
import com.bydmate.bricks.WeatherSchedule
import com.bydmate.bricks.WeatherState
import com.bydmate.bricks.WeatherStep
import com.bydmate.bricks.fixFor
import com.bydmate.bricks.query
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The weather of the «Конструктор» home (ruling 19): one state per query, refreshed by [run] while the
 * home is on screen. The last reports are cached in [CACHE_PREFS] (not backed up) and shown at start
 * before any network.
 */
object WeatherRuntime {
    const val CACHE_PREFS = "bydmate_bricks_weather"
    const val TICK_MS = 60_000L
    private const val CACHE_KEY = "reports"

    private val book = WeatherBook()
    val state: StateFlow<Map<String, WeatherState>> get() = book.state

    @Volatile private var loaded = false

    /** Reads the cache and the saved location once per process (call it off the main thread). */
    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            book.load(WeatherCodec.decode(prefs(context).getString(CACHE_KEY, null)))
            WeatherLocation.init(context)
            loaded = true
        }
    }

    /**
     * Fetches the one app-wide location ([WeatherLocation]) every [TICK_MS] until cancelled; a success is
     * written to the cache. The point is re-read each tick, so a setting change takes effect without a restart.
     */
    suspend fun run(context: Context): Nothing {
        val app = context.applicationContext
        withContext(Dispatchers.IO) { ensureLoaded(app) }
        val http = EntryPointAccessors.fromApplication(app, WeatherEntryPoint::class.java).http()
        val source = weatherSource(WeatherProvider.OPEN_METEO, http)
        while (true) {
            // Read in the loop, never in composition.
            val setting = WeatherLocation.state.value
            val gps = setting.fixFor(TrackingService.lastLocation.value?.let { it.latitude to it.longitude })
            if (book.tick(setOf(setting.query()), gps, System.currentTimeMillis(), source)) {
                val raw = WeatherCodec.encode(book.reports())
                withContext(Dispatchers.IO) { prefs(app).edit().putString(CACHE_KEY, raw).apply() }
            }
            // Sleep until the next refresh, or wake at once when the location changes (a new city refetches now).
            withTimeoutOrNull(TICK_MS) { WeatherLocation.state.drop(1).first() }
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
}

/** The states and one refresh pass over them; no Android, so it is tested on the JVM. */
internal class WeatherBook {
    private val _state = MutableStateFlow<Map<String, WeatherState>>(emptyMap())
    val state: StateFlow<Map<String, WeatherState>> = _state.asStateFlow()

    /** Cached reports; a state the refresher already has wins. */
    fun load(cached: Map<String, WeatherReport>) {
        _state.update { cur -> cached.mapValues { WeatherState(it.value) } + cur }
    }

    fun reports(): Map<String, WeatherReport> =
        _state.value.mapNotNull { (k, s) -> s.report?.let { k to it } }.toMap()

    /**
     * Prunes the states to [queries], then marks or fetches what [WeatherSchedule.steps] says. A state off
     * [queries] stays while its report is younger than [KEEP_MS] (the other home's card or brick, on a key of
     * its own), so [reports] keeps writing it to the cache; issue-only states and older reports go.
     * Offline (any failure) keeps the last report. A place out of range never gets here:
     * [WeatherQuery.place] drops it, so it is «no place» before any request.
     * Returns whether a fetch succeeded.
     */
    suspend fun tick(queries: Set<WeatherQuery>, gps: Pair<Double, Double>?, nowMs: Long, source: WeatherSource): Boolean {
        val byKey = queries.associateBy { it.key }
        _state.update { m ->
            m.filter { (k, s) -> k in byKey || s.report.let { it != null && nowMs - it.fetchedAtMs < KEEP_MS } }
                .mapValues { (k, s) ->
                    // A place found since (a fix, a city) lifts «no place» even when no fetch is due.
                    if (s.issue == WeatherIssue.NO_PLACE && byKey[k]?.place(gps) != null) s.copy(issue = null) else s
                }
        }
        var ok = false
        for (step in WeatherSchedule.steps(queries, _state.value, gps, nowMs)) {
            when (step) {
                is WeatherStep.Mark -> put(step.query.key) { (it ?: WeatherState()).copy(issue = step.issue) }
                is WeatherStep.Fetch -> {
                    val next = try {
                        WeatherSchedule.ok(source.fetch(step.lat, step.lon, nowMs), nowMs).also { ok = true }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (@Suppress("TooGenericExceptionCaught") _: Exception) {
                        // IOException, WeatherParseException, or anything OkHttp throws: keep the last report.
                        WeatherSchedule.failed(_state.value[step.query.key], WeatherIssue.OFFLINE, nowMs)
                    }
                    put(step.query.key) { next }
                }
            }
        }
        return ok
    }

    private companion object {
        /** How long a report off the current queries is kept for its home's return: 24 h. */
        const val KEEP_MS = 86_400_000L
    }

    private inline fun put(key: String, crossinline f: (WeatherState?) -> WeatherState) {
        _state.update { it + (key to f(it[key])) }
    }
}
