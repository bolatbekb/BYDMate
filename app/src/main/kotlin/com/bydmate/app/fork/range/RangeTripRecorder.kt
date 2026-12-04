package com.bydmate.app.fork.range

import android.content.SharedPreferences
import android.util.Log
import java.io.File

/**
 * Keeps the range forecasts of a trip from its start to its end and appends one row per finished trip to the
 * comparison CSV (newest [RangeTripRecord.KEEP_ROWS] kept). Never throws: a failure is logged once and skipped.
 * Fork-owned glue (the text forms are in [RangeTripRecord], unit-tested).
 */
class RangeTripRecorder(private val prefs: SharedPreferences?, private val csv: File) {
    @Volatile private var reported = false

    /** The trip started: its forecasts are kept (in prefs, a restart mid-trip keeps them). */
    fun onStart(start: RangeTripStart) = guard {
        prefs?.edit()?.putString(KEY_START, RangeTripRecord.encodeStart(start))?.apply()
    }

    /** The forecasts kept for the trip that started at [startMs], or null. */
    fun startOf(startMs: Long?): RangeTripStart? = guard {
        RangeTripRecord.decodeStart(prefs?.getString(KEY_START, null))?.takeIf { startMs != null && it.startMs == startMs }
    }

    /** One CSV row for a finished trip. */
    @Synchronized
    fun onEnd(endMs: Long, start: RangeTripStart?, raw: ConsumptionModel, fact: TripFact) {
        guard {
            val existing = if (csv.exists()) csv.readLines() else emptyList()
            val lines = RangeTripRecord.appended(existing, RangeTripRecord.csvRow(endMs, start?.comparison, raw, fact))
            csv.parentFile?.mkdirs()
            val tmp = File(csv.parentFile, csv.name + ".tmp")
            tmp.writeText(lines.joinToString("\n", postfix = "\n"))
            if (!tmp.renameTo(csv)) {
                csv.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    /** The CSV for the diagnostic dump (empty when there is none or it cannot be read). */
    fun lines(): List<String> = guard { if (csv.exists()) csv.readLines() else emptyList() }.orEmpty()

    private inline fun <T> guard(body: () -> T): T? = try {
        body()
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { // recording must never cost the trip
        if (!reported) {
            reported = true
            runCatching { Log.w(TAG, "range compare record failed (reported once): ${e.message}") }
        }
        null
    }

    companion object {
        private const val TAG = "RangeTripRecorder"
        private const val KEY_START = "range_trip_start"
        const val FILE = "fork_range_compare.csv"
        const val FILE_DEMO = "fork_range_compare_demo.csv"

        /** The process-wide recorder, set by the live trip at start (null before). */
        @Volatile var current: RangeTripRecorder? = null
    }
}
