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
 * The drop cell a drag is over, told only when it changes: null while the brick is over its own cells
 * and at the drag's end, so a finger that stays inside one cell says nothing.
 */
internal class HoverTrack {
    private var last: CellRect? = null

    /** The drag of a brick at [own] is over [to]: [report] the hover if it changed. */
    fun at(own: CellRect, to: CellRect, report: (CellRect?) -> Unit) = tell(to.takeIf { it != own }, report)

    /** The drag ended or was cancelled: [report] null unless it already was. */
    fun end(report: (CellRect?) -> Unit) = tell(null, report)

    private fun tell(next: CellRect?, report: (CellRect?) -> Unit) {
        if (next == last) return
        last = next
        report(next)
    }
}

/**
 * Settles a [hover] of the editor (a brick id and its drop cell): null is [set] at once (the finger is
 * back on the brick's own cells or let go), anything else only after it held [delayMs]. Run it in an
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
 * The push preview's shift of a brick at [rect] (px of [cellPx]), read at draw time: it glides to
 * [pushedTo] and back. When [rect] itself changes (a drop landed) the new shift is drawn in the very
 * frame the brick stands on its new box, and the animation is snapped to it, so a pushed brick neither
 * jumps nor slides a second time.
 */
@Composable
internal fun rememberPushShift(rect: CellRect, pushedTo: CellRect?, cellPx: CellSize): () -> Offset {
    val anim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    // The rect the animation's value belongs to; until the effect catches up with a new rect, the target is drawn.
    var base by remember { mutableStateOf(rect) }
    val target = pushShift(rect, pushedTo, cellPx)
    val now by rememberUpdatedState(rect)
    val goal by rememberUpdatedState(target)
    LaunchedEffect(rect, target) {
        if (base != rect) {
            anim.snapTo(target)
            base = rect
        } else {
            anim.animateTo(target)
        }
    }
    return { if (base == now) anim.value else goal }
}
