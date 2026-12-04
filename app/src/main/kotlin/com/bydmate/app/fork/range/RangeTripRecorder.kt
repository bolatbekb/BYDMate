package com.bydmate.app.fork.range

import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

/**
 * Keeps the range forecasts of a trip from its start to its end and appends one row per finished trip to the
 * comparison CSV (newest [RangeTripRecord.KEEP_ROWS] kept). The file work runs on its own IO lane, never in the
 * caller; a failure is logged once and skipped, the old file is kept. Fork-owned glue (the text forms are in
 * [RangeTripRecord], unit-tested).
 */
class RangeTripRecorder(private val prefs: SharedPreferences?, private val csv: File) {
    @Volatile private var reported = false

    @OptIn(ExperimentalCoroutinesApi::class)
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    /** The file name actually written and read (for the dump header). */
    val fileName: String get() = csv.name

    /** The trip started: its forecasts are kept (in prefs, a restart mid-trip keeps them). */
    fun onStart(start: RangeTripStart) {
        guard { prefs?.edit()?.putString(KEY_START, RangeTripRecord.encodeStart(start))?.apply() }
    }

    /** The forecasts kept for the trip that started at [startMs], or null. */
    fun startOf(startMs: Long?): RangeTripStart? = guard {
        RangeTripRecord.decodeStart(prefs?.getString(KEY_START, null))?.takeIf { startMs != null && it.startMs == startMs }
    }

    /** One CSV row for a finished trip, written later on the IO lane. */
    fun onEnd(endMs: Long, start: RangeTripStart?, raw: ConsumptionModel, fact: TripFact) {
        val row = guard { RangeTripRecord.csvRow(endMs, start?.comparison, raw, fact) } ?: return
        guard { io.launch { guard { append(row) } } }
    }

    /** Rewrites the file through a synced temp file and a rename; a failed rename keeps the old file. */
    private fun append(row: String) {
        val existing = if (csv.exists()) csv.readLines() else emptyList()
        val lines = RangeTripRecord.appended(existing, row)
        csv.parentFile?.mkdirs()
        val tmp = File(csv.parentFile, csv.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(lines.joinToString("\n", postfix = "\n").toByteArray(Charsets.UTF_8))
            out.flush()
            out.fd.sync()
        }
        if (!tmp.renameTo(csv)) {
            tmp.delete()
            report("rename of ${tmp.name} failed, the old file is kept")
        }
    }

    /** The CSV for the diagnostic dump (empty when there is none or it cannot be read). */
    fun lines(): List<String> = guard { if (csv.exists()) csv.readLines() else emptyList() }.orEmpty()

    private inline fun <T> guard(body: () -> T): T? = try {
        body()
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { // recording must never cost the trip
        report(e.message)
        null
    }

    private fun report(what: String?) {
        if (reported) return
        reported = true
        runCatching { Log.w(TAG, "range compare record failed (reported once): $what") }
    }

    companion object {
        private const val TAG = "RangeTripRecorder"
        private const val KEY_START = "range_trip_start"
        const val FILE = "fork_range_compare.csv"
        const val FILE_DEMO = "fork_range_compare_demo.csv"
        const val PREFS = "bydmate_range_trip"
        const val PREFS_DEMO = "bydmate_range_trip_demo"

        /** The process-wide recorder, set by the live trip at start (null before). */
        @Volatile var current: RangeTripRecorder? = null
    }
}
