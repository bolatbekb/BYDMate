package com.bydmate.app.fork

import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * A handler that only logs: a coroutine that fails on a long-lived fork scope is reported under [tag]
 * and never rethrown into the main thread or the service. Cancellation never reaches a handler.
 * fork-local.
 */
fun logOnlyHandler(tag: String): CoroutineExceptionHandler = CoroutineExceptionHandler { _, t ->
    runCatching { Log.w(tag, "coroutine failed, degraded: ${t.javaClass.simpleName}", t) }
}

/** A process-long scope (supervisor + [logOnlyHandler]): one failing child neither kills the others nor the app. fork-local. */
fun safeScope(tag: String, dispatcher: CoroutineDispatcher = Dispatchers.Default): CoroutineScope =
    CoroutineScope(SupervisorJob() + dispatcher + logOnlyHandler(tag))

/** The wait before retry number [attempt] (0-based) of a failed long-lived flow: 5 s, 30 s, then every 5 min. fork-local. */
fun retryBackoffMs(attempt: Long): Long = RETRY_BACKOFF_MS[attempt.coerceIn(0L, RETRY_BACKOFF_MS.lastIndex.toLong()).toInt()]

private val RETRY_BACKOFF_MS = longArrayOf(5_000L, 30_000L, 5 * 60_000L)
