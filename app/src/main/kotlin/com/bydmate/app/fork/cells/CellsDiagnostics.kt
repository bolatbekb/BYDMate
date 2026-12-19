package com.bydmate.app.fork.cells

import android.os.SystemClock
import com.bydmate.app.fork.cells.collect.CellsStartup
import com.bydmate.app.fork.cells.data.StreamStatus
import com.bydmate.app.fork.cells.stream.CellStreamSnapshot
import com.bydmate.app.fork.cells.stream.NO_TEMP
import com.bydmate.app.fork.cells.stream.NO_VALUE
import com.bydmate.app.fork.cells.stream.listenerText

private const val HEADER = "--- cells stream (fork) ---"

/**
 * The battery check's part of the diagnostic dump: is collection on, what the collector thinks of
 * the stream, and the helper's last snapshot — which listener kind it uses (DiLink 3/4 fallback),
 * how many raw buffers and BMS frames arrived, how many cells and probes were seen. Lets a car whose
 * cells never show be read from the ordinary dump.
 */
object CellsDiagnostics {

    fun lines(): List<String> = runCatching {
        val entry = CellsStartup.entry ?: return listOf(HEADER, "(collector not started)")
        val collector = entry.collector()
        lines(
            collectOn = entry.settings().config.value.collect,
            status = collector.stream.value,
            snap = collector.lastSnapshot,
            elapsedNowMs = SystemClock.elapsedRealtime(),
        )
    }.getOrElse { listOf(HEADER, "(unavailable: ${it.javaClass.simpleName})") }

    /** [elapsedNowMs]: the helper's clock now (both run on elapsedRealtime of the head unit). */
    internal fun lines(collectOn: Boolean, status: StreamStatus?, snap: CellStreamSnapshot?, elapsedNowMs: Long): List<String> =
        buildList {
            add(HEADER)
            val st = status?.let { s ->
                val counts = if (s.reportedCells >= 0 || s.reportedProbes >= 0) " reported cells=${s.reportedCells} probes=${s.reportedProbes}" else ""
                " state=${s.state}$counts detail=${s.detail.ifEmpty { "-" }}"
            } ?: " state=-"
            add("collect=${if (collectOn) "on" else "off"}$st")
            if (snap == null) {
                add("snapshot: (none yet)")
                return@buildList
            }
            add("snapshot: age_s=${ageS(elapsedNowMs, snap.nowMs)} listening=${snap.listening} registration=${snap.registration}")
            add("listener=${listenerText(snap.listener)} buffers=${if (snap.buffers < 0) "-" else snap.buffers}")
            val frameAge = if (snap.lastFrameMs > 0L) ageS(snap.nowMs, snap.lastFrameMs) else "-"
            add("frames=${snap.frames} rejected=${snap.rejected} last_frame_age_s=$frameAge")
            add(
                "declared cells=${snap.declaredCells} probes=${snap.declaredProbes} " +
                    "seen cells=${snap.cellMv.count { it != NO_VALUE }} probes=${snap.probeC.count { it != NO_TEMP }}",
            )
        }

    private fun ageS(nowMs: Long, thenMs: Long): String = if (nowMs >= thenMs) ((nowMs - thenMs) / 1000).toString() else "-"
}
