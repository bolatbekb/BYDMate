package com.bydmate.bricks

data class HistoryPoint(val tMs: Long, val v: Double?)

/** Per-key time series for graph bricks. A null value is a gap marker. Thread-safe (collector writes, UI reads). */
class HistoryBuffer(private val keepMs: Long = 60 * 60_000L) {
    private val series = HashMap<String, ArrayDeque<HistoryPoint>>()

    @Synchronized
    fun add(key: String, tMs: Long, v: Double?) {
        val q = series.getOrPut(key) { ArrayDeque() }
        if (q.isNotEmpty() && tMs < q.last().tMs) q.clear() // the wall clock went back
        q.addLast(HistoryPoint(tMs, v))
        while (q.isNotEmpty() && q.first().tMs < tMs - keepMs) q.removeFirst()
    }

    @Synchronized
    fun window(key: String, nowMs: Long, minutes: Int): List<HistoryPoint> {
        val from = nowMs - minutes * 60_000L
        return series[key]?.filter { it.tMs >= from } ?: emptyList()
    }

    @Synchronized
    fun retain(keys: Set<String>) {
        series.keys.retainAll(keys)
    }
}
