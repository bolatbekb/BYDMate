package com.bydmate.app.fork.bricks.weather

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
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * The weather of the «Конструктор» home (ruling 19): one state per query, refreshed by [run] while the
 * home is on screen. The last reports are cached in [CACHE_PREFS] (not backed up) and shown at start
 * before any network.
 */
object BrickWeather {
    const val CACHE_PREFS = "bydmate_bricks_weather"
    const val TICK_MS = 60_000L
    private const val CACHE_KEY = "reports"

    private val book = WeatherBook()
    val state: StateFlow<Map<String, WeatherState>> get() = book.state

    @Volatile private var loaded = false

    /** Reads the cache once per process (call it off the main thread). */
    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            book.load(WeatherCodec.decode(prefs(context).getString(CACHE_KEY, null)))
            loaded = true
        }
    }

    /** Fetches what is due every [TICK_MS] until cancelled; a success is written to the cache. */
    suspend fun run(context: Context, queries: Set<WeatherQuery>): Nothing {
        val app = context.applicationContext
        withContext(Dispatchers.IO) { ensureLoaded(app) }
        val http = EntryPointAccessors.fromApplication(app, BricksWeatherEntryPoint::class.java).http()
        val source = weatherSource(WeatherProvider.OPEN_METEO, http)
        while (true) {
            // Read in the loop, never in composition.
            val gps = TrackingService.lastLocation.value?.let { it.latitude to it.longitude }
            if (book.tick(queries, gps, System.currentTimeMillis(), source)) {
                val raw = WeatherCodec.encode(book.reports())
                withContext(Dispatchers.IO) { prefs(app).edit().putString(CACHE_KEY, raw).apply() }
            }
            delay(TICK_MS)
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
