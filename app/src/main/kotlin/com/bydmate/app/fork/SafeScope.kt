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
