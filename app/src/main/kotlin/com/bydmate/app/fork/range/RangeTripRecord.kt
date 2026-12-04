package com.bydmate.app.fork.range

import java.util.Locale

/** What a finished trip actually did, for the comparison with the forecasts. null = unknown. Fork-owned, pure. */
data class TripFact(
    val km: Double?,
    val fuelL: Double?,
    val dsoc: Int?,
    val dkwh: Double?,
    val hevKm: Double?,
) {
    /** km on electricity = distance − engine km. */
    val evKm: Double? get() = if (km != null && hevKm != null) (km - hevKm).coerceAtLeast(0.0) else null

    companion object {
        private const val PERCENT = 100.0

        @Suppress("LongParameterList") // independent trip readings
        fun of(km: Double?, fuelL: Double?, hevKm: Double?, socStart: Int?, socEnd: Int?, capacityKwh: Double?): TripFact {
            val dsoc = if (socStart != null && socEnd != null) socEnd - socStart else null
            val dkwh = if (dsoc != null && capacityKwh != null) dsoc / PERCENT * capacityKwh else null
            return TripFact(km, fuelL, dsoc, dkwh, hevKm)
        }
    }
}

/** The forecasts at a trip's start, kept until its end (also across a restart). */
data class RangeTripStart(val startMs: Long, val soc: Int?, val comparison: RangeComparison)

/**
 * Text forms of the range comparison records: the trip log's fact fields, the trip-start memo and the CSV row of
 * `fork_range_compare.csv` (one per finished trip, newest [KEEP_ROWS] kept). Pure, fork-owned.
 */
object RangeTripRecord {
    const val KEEP_ROWS = 2000

    /** The end reading counts as the trip's end only this close to the session's last seen moment. */
    const val END_FRESH_MS = 2 * 60_000L
    const val CSV_HEADER = "end_ts,start_A_fuel_km,start_A_total_km,start_B_fuel_km,start_B_total_km," +
        "start_car_fuel_km,start_car_total_km,lPerKmA,lPerKmB,kwhPerKm,fact_km,fact_fuel_l,fact_dsoc,fact_dkwh,fact_hev_km"

    /** The trip log's end-of-trip fact: `| fact km=.. fuel=.. dsoc=.. dkwh=.. ev_km=.. hev_km=..`. */
    fun factFields(f: TripFact): List<Pair<String, Any?>> = listOf(
        "| fact km" to f.km, "fuel" to f.fuelL, "dsoc" to f.dsoc, "dkwh" to f.dkwh, "ev_km" to f.evKm, "hev_km" to f.hevKm,
    )

    /**
     * True when the reading at [readingAtMs] is the trip's own end: within [maxMs] of the session's [lastSeenMs].
     * A trip closed at the next wake (sleep, boot, a gap) is not — its soc may follow an overnight charge.
     */
    fun endReadingFresh(readingAtMs: Long, lastSeenMs: Long?, maxMs: Long = END_FRESH_MS): Boolean =
        lastSeenMs != null && readingAtMs > 0L && kotlin.math.abs(readingAtMs - lastSeenMs) <= maxMs

    /** `late=1` on an end line whose reading came too late (its battery delta is then unknown). */
    fun lateFields(late: Boolean): List<Pair<String, Any?>> = if (late) listOf("late" to 1) else emptyList()

    /** One CSV row; unknown values are empty fields; decimals with a dot. */
    fun csvRow(endMs: Long, start: RangeComparison?, raw: ConsumptionModel, fact: TripFact): String = listOf(
        endMs.toString(),
        int(start?.a?.fuelKm), int(start?.a?.totalKm), int(start?.b?.fuelKm), int(start?.b?.totalKm),
        int(start?.car?.fuelKm), int(start?.car?.totalKm),
        num(raw.lPerKm, 4), num(raw.lPerKmB, 4), num(raw.kwhPerKm, 4),
        num(fact.km, 2), num(fact.fuelL, 2), int(fact.dsoc), num(fact.dkwh, 2), num(fact.hevKm, 2),
    ).joinToString(",")

    /** The file's lines after appending [row]: the header once on top, then the newest [keep] rows. */
    fun appended(existing: List<String>, row: String, keep: Int = KEEP_ROWS): List<String> {
        val rows = existing.filter { it.isNotBlank() && it != CSV_HEADER } + row
        return listOf(CSV_HEADER) + rows.takeLast(keep)
    }

    fun encodeStart(s: RangeTripStart): String {
        val c = s.comparison
        return (listOf(s.startMs.toString(), int(s.soc)) + listOf(c.a, c.b, c.car).flatMap { r -> listOf(int(r.evKm), int(r.fuelKm), int(r.totalKm)) })
            .joinToString(";")
    }

    /** The memo back, or null if it is missing or malformed. */
    fun decodeStart(raw: String?): RangeTripStart? {
        val p = raw?.split(";") ?: return null
        if (p.size != START_FIELDS) return null
        val startMs = p[0].toLongOrNull() ?: return null
        fun i(k: Int) = p[k].toIntOrNull()
        fun r(k: Int) = RealRange(i(k), i(k + 1), i(k + 2))
        return RangeTripStart(startMs, i(1), RangeComparison(r(2), r(5), r(8)))
    }

    private const val START_FIELDS = 11

    private fun int(v: Int?): String = v?.toString() ?: ""

    private fun num(v: Double?, decimals: Int): String =
        v?.takeIf { it.isFinite() }?.let { String.format(Locale.ROOT, "%.${decimals}f", it) } ?: ""
}
