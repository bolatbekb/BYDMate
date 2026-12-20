package com.bydmate.app.fork.disus

import com.bydmate.app.data.vehicle.BatchReadItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** The transact code of a plain int read (getIntValue), as the native reader uses. */
private const val READ_TX = 5

/** The demo cycle: each level for [DEMO_WINDOW_MS], moving in the last [DEMO_MOVE_MS] before the next. */
private const val DEMO_WINDOW_MS = 20_000L
private const val DEMO_MOVE_MS = 5_000L

/**
 * Cold flow of the suspension state: while it is collected, reads [DisusFids] every [pollMs] through [read]
 * ([com.bydmate.app.data.vehicle.HelperClient.readBatch]); a field whose read status is not 0 is dropped, a whole
 * reply of null emits null (the tile shows «no data»). The poll stops as soon as nothing collects.
 */
fun disusFlow(read: suspend (List<BatchReadItem>) -> List<Pair<Int, Int>>?, pollMs: Long = 1_000L): Flow<DisusReading?> = flow {
    val items = DisusFids.all.map { BatchReadItem(READ_TX, it.first, it.second) }
    while (true) {
        val reply = read(items)
        if (reply == null) {
            emit(null)
        } else {
            emit(decodeDisus(DisusFids.all.indices.map { i ->
                reply.getOrNull(i)?.let { (status, value) -> value.takeIf { status == 0 } }
            }))
        }
        delay(pollMs)
    }
}

/** A lively demo (no car): steps through all five levels, rising or dropping just before each change. */
fun demoDisus(nowMs: Long): DisusReading {
    val levels = DisusLevel.entries
    val step = (nowMs / DEMO_WINDOW_MS).toInt()
    val level = levels[step.mod(levels.size)]
    val next = levels[(step + 1).mod(levels.size)]
    val moving = nowMs % DEMO_WINDOW_MS >= DEMO_WINDOW_MS - DEMO_MOVE_MS
    val move = when {
        !moving -> DisusMove.NONE
        next.ordinal > level.ordinal -> DisusMove.UP
        else -> DisusMove.DOWN
    }
    return DisusReading(level, move, clearanceMm = 180 + level.ordinal * 30, heightMm = 1800 + level.ordinal * 50)
}
