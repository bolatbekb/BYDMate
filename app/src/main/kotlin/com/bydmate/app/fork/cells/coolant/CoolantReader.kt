package com.bydmate.app.fork.cells.coolant

import com.bydmate.app.data.vehicle.BatchReadItem
import com.bydmate.app.fork.fidprobe.FrontierJudge
import com.bydmate.app.fork.fidprobe.Resolution

private const val MIN_C = -39
private const val MAX_C = 150

/** −39..150 is a temperature; 65535 (no sensor), −40 (sensor fault) and everything else is none. Used by the demo. */
fun coolantOrNull(raw: Int): Int? = if (raw in MIN_C..MAX_C) raw else null

interface CoolantReader {
    /** Null = no value (not resolved on this car, read failed, status not 0, or a sentinel). */
    suspend fun readC(): Int?
}

/**
 * Coolant °C read at the address the frontier resolver chose for this car ([resolution] = COOLANT_C). When the
 * signal is not [Resolution.Accepted] (unsupported / still pending), returns null without touching the car. The
 * value is re-checked with the candidate's own envelope. getInt only, never a write. fork-local.
 */
class HelperCoolantReader(
    private val readBatch: suspend (List<BatchReadItem>) -> List<Pair<Int, Int>>?,
    private val resolution: () -> Resolution,
) : CoolantReader {
    override suspend fun readC(): Int? {
        val candidate = (resolution() as? Resolution.Accepted)?.candidate ?: return null
        val reply = readBatch(listOf(BatchReadItem(candidate.transact, candidate.device, candidate.fid))) ?: return null
        val (status, value) = reply.firstOrNull() ?: return null
        if (status != 0) return null
        return (FrontierJudge.judge(candidate, value) as? FrontierJudge.JudgeResult.Pass)?.decoded
    }
}
