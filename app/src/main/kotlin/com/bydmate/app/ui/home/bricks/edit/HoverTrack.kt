package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.bydmate.app.ui.home.bricks.CellSize
import com.bydmate.bricks.CellRect
import kotlinx.coroutines.delay

/**
 * The drop cell a drag is over, told only when it changes, so a finger that stays inside one cell says
 * nothing. Back over its own cells the drag tells its own rect (its push preview is empty), not null:
 * a finger hesitating on the line between its own cells and a target goes through the same debounce as
 * any other move, and the neighbours do not bounce. Only the drag's end tells null.
 */
internal class HoverTrack {
    private var last: CellRect? = null

    /** The drag of a brick is over [to] (its own rect included): [report] the hover if it changed. */
    fun at(to: CellRect, report: (CellRect?) -> Unit) = tell(to, report)

    /** The drag ended or was cancelled: [report] null unless it already was. */
    fun end(report: (CellRect?) -> Unit) = tell(null, report)

    private fun tell(next: CellRect?, report: (CellRect?) -> Unit) {
        if (next == last) return
        last = next
        report(next)
    }
}

/**
 * Settles a [hover] of the editor (a brick id and its drop cell): null is [set] at once (the drag
 * ended), anything else (its own cells included) only after it held [delayMs]. Run it in an
 * effect keyed on [hover]: a new hover cancels the wait, so a finger crossing a cell line back and forth
 * faster than [delayMs] never changes what was settled.
 */
internal suspend fun <H : Any> settleHover(hover: H?, delayMs: Long, set: (H?) -> Unit) {
    if (hover == null) {
        set(null)
        return
    }
    delay(delayMs)
    set(hover)
}

/**
 * The hover whose push is shown: the [settled] one, but none at all as soon as the live [hover] is null,
 * in the same frame (the effect that clears [settled] runs a frame later).
 */
internal fun <H : Any> shownHover(hover: H?, settled: H?): H? = if (hover == null) null else settled

/** How far a brick at [rect] is drawn from its box when its push preview puts it at [to] (px of [cell]). */
internal fun pushShift(rect: CellRect, to: CellRect?, cell: CellSize): Offset =
    if (to == null) Offset.Zero else Offset((to.col - rect.col) * cell.w, (to.row - rect.row) * cell.h)

/**
 * The shift that keeps a brick where it stood when its [rect] changed from [was] to [now] while it was
 * drawn [anim] off its old box: the old place relative to the new box. A brick not shifted ([anim] zero:
 * the dragged one, a resize, undo, «Упорядочить») takes [goal] at once instead, without a glide.
 */
internal fun landedShift(anim: Offset, was: CellRect, now: CellRect, cell: CellSize, goal: Offset): Offset =
    if (anim == Offset.Zero) goal else anim + pushShift(now, was, cell)

/**
 * The push preview's shift of a brick at [rect] (px of [cellPx]), read at draw time: it glides to
 * [pushedTo] and back. When [rect] itself changes (a drop landed) the brick is drawn in that very frame
 * where it stood ([landedShift]) and glides on from there to its new shift, so a pushed brick neither
 * jumps nor slides a second time, even when the drop came in the middle of its glide.
 */
@Composable
internal fun rememberPushShift(rect: CellRect, pushedTo: CellRect?, cellPx: CellSize): () -> Offset {
    val anim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    // The rect the animation's value belongs to; until the effect catches up with a new rect, landedShift is drawn.
    var base by remember { mutableStateOf(rect) }
    val target = pushShift(rect, pushedTo, cellPx)
    val now by rememberUpdatedState(rect)
    val goal by rememberUpdatedState(target)
    val cell by rememberUpdatedState(cellPx)
    LaunchedEffect(rect, target) {
        if (base != rect) {
            val from = landedShift(anim.value, base, rect, cell, target)
            anim.snapTo(from)
            base = rect
        }
        anim.animateTo(target)
    }
    return { if (base == now) anim.value else landedShift(anim.value, base, now, cell, goal) }
}
