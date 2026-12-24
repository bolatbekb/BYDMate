package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.IntSize
import com.bydmate.bricks.TwoFinger
import com.bydmate.bricks.TwoFingerGesture

/**
 * A long press anywhere under this modifier, over the children's own taps and swipes: it watches the
 * pointer before them (the Initial pass) and takes nothing until the press is held for the long-press
 * timeout without moving past the touch slop. Then it fires [onLongPress] and takes every event up to
 * the release, so a key under the finger never clicks and the pager never swipes. A tap, a swipe or
 * an early release is left to the children untouched. A press that starts while not [enabled] is
 * ignored.
 *
 * App tiles (owner 2026-12-24): where [inAppTile] says a press began, one finger is the app's — its
 * long press too. Two fingers held still anywhere are the editor's long press; two fingers swiped
 * left or right over an app tile turn the page ([onPage]: +1 next, -1 back), a pinch stays the app's.
 *
 * A node rather than pointerInput(enabled): [onLongPress] usually turns [enabled] off (the editor
 * opens), and a restarted pointerInput would drop the press in the middle, letting its release reach
 * the key under the finger.
 */
fun Modifier.longPressAnywhere(
    enabled: Boolean,
    onLongPress: () -> Unit,
    inAppTile: (Offset) -> Boolean = { false },
    onPage: (Int) -> Unit = {},
): Modifier = this then LongPressElement(enabled, onLongPress, inAppTile, onPage)

private data class LongPressElement(
    val enabled: Boolean,
    val onLongPress: () -> Unit,
    val inAppTile: (Offset) -> Boolean,
    val onPage: (Int) -> Unit,
) : ModifierNodeElement<LongPressNode>() {
    override fun create() = LongPressNode(enabled, onLongPress, inAppTile, onPage)

    override fun update(node: LongPressNode) {
        node.enabled = enabled
        node.onLongPress = onLongPress
        node.inAppTile = inAppTile
        node.onPage = onPage
    }
}

private class LongPressNode(
    var enabled: Boolean,
    var onLongPress: () -> Unit,
    var inAppTile: (Offset) -> Boolean,
    var onPage: (Int) -> Unit,
) : DelegatingNode(), PointerInputModifierNode {
    private val input = delegate(
        SuspendingPointerInputModifierNode {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (!enabled) return@awaitEachGesture
                val app = inAppTile(down.position)
                when (val first = firstFinger(down, app, viewConfiguration.longPressTimeoutMillis, viewConfiguration.touchSlop)) {
                    FirstFinger.Held -> {
                        onLongPress()
                        swallowUntilUp()
                    }
                    is FirstFinger.Second -> secondFinger(down.id, first.event, app)
                    FirstFinger.Done -> Unit
                }
            }
        },
    )

    /** Two fingers down: held still → the editor; swiped sideways over an app tile → a page; a pinch → the app's. */
    private suspend fun AwaitPointerEventScope.secondFinger(firstId: PointerId, event: PointerEvent, app: Boolean) {
        val start = TwoDown.of(event, firstId) ?: return
        val slop = viewConfiguration.touchSlop
        val deadline = start.downAt + viewConfiguration.longPressTimeoutMillis
        var moved = false
        while (true) {
            val e = nextEvent(if (moved) null else deadline)
            if (e == null) { // both held still for the long-press timeout
                onLongPress()
                swallowUntilUp()
                return
            }
            val step = start.step(e, slop) ?: return // a finger lifted
            moved = moved || step.moved
            // outside the app tiles two moving fingers are the pager's and the children's
            val verdict = if (app) step.gesture else if (moved) TwoFingerGesture.PINCH else TwoFingerGesture.UNDECIDED
            when (verdict) {
                TwoFingerGesture.PAGE_NEXT -> return turn(+1)
                TwoFingerGesture.PAGE_PREV -> return turn(-1)
                TwoFingerGesture.PINCH -> return
                TwoFingerGesture.UNDECIDED -> Unit
            }
        }
    }

    private suspend fun AwaitPointerEventScope.turn(dir: Int) {
        onPage(dir)
        swallowUntilUp()
    }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) =
        input.onPointerEvent(pointerEvent, pass, bounds)

    override fun onCancelPointerInput() = input.onCancelPointerInput()
}

/** The next event; with a [deadline] (uptime ms), null once it passes first. */
private suspend fun AwaitPointerEventScope.nextEvent(deadline: Long?): PointerEvent? {
    if (deadline == null) return awaitPointerEvent(PointerEventPass.Initial)
    val wait = deadline - android.os.SystemClock.uptimeMillis()
    return if (wait <= 0) null else withTimeoutOrNull(wait) { awaitPointerEvent(PointerEventPass.Initial) }
}

/** Two fingers as they came down: where each was and how far apart; [step] reads a later event against that. */
private class TwoDown(val a: PointerId, val b: PointerId, val a0: Offset, val b0: Offset, val downAt: Long) {
    private val gap0 = (a0 - b0).getDistance()

    class Step(val moved: Boolean, val gesture: TwoFingerGesture)

    /** Null once either finger is up. */
    fun step(e: PointerEvent, slop: Float): Step? {
        val ca = e.changes.firstOrNull { it.id == a }?.takeIf { it.pressed } ?: return null
        val cb = e.changes.firstOrNull { it.id == b }?.takeIf { it.pressed } ?: return null
        val da = ca.position - a0
        val db = cb.position - b0
        val spread = (ca.position - cb.position).getDistance() - gap0
        return Step(da.getDistance() > slop || db.getDistance() > slop, TwoFinger.classify(da.x, da.y, db.x, db.y, spread, slop))
    }

    companion object {
        fun of(e: PointerEvent, firstId: PointerId): TwoDown? {
            val first = e.changes.firstOrNull { it.id == firstId } ?: return null
            val second = e.changes.firstOrNull { it.id != firstId && it.pressed } ?: return null
            return TwoDown(firstId, second.id, first.position, second.position, second.uptimeMillis)
        }
    }
}

/** What the first finger did: held for the long press, let a second finger down, or ended (released, moved, the app's). */
private sealed interface FirstFinger {
    data object Held : FirstFinger
    data class Second(val event: PointerEvent) : FirstFinger
    data object Done : FirstFinger
}

/**
 * The first finger alone: held still for [timeout] → [FirstFinger.Held] (outside an app tile; inside, the long press is
 * the app's and this keeps waiting for a second finger); a second finger down → [FirstFinger.Second]; released, or moved
 * outside an app tile (the children's swipe) → [FirstFinger.Done]. Touches nothing.
 */
private suspend fun AwaitPointerEventScope.firstFinger(down: PointerInputChange, app: Boolean, timeout: Long, slop: Float): FirstFinger {
    var moved = false
    val deadline = down.uptimeMillis + timeout
    var now = down.uptimeMillis
    while (true) {
        val waitFor = deadline - now
        val e = if (!app && !moved && waitFor > 0) {
            withTimeoutOrNull(waitFor) { awaitPointerEvent(PointerEventPass.Initial) } ?: return FirstFinger.Held
        } else if (!app && !moved) {
            return FirstFinger.Held
        } else {
            awaitPointerEvent(PointerEventPass.Initial)
        }
        now = e.changes.maxOfOrNull { it.uptimeMillis } ?: now
        val c = e.changes.firstOrNull { it.id == down.id } ?: return FirstFinger.Done
        if (!c.pressed) return FirstFinger.Done
        if (e.changes.count { it.pressed } >= 2) return FirstFinger.Second(e)
        if ((c.position - down.position).getDistance() > slop) {
            moved = true
            if (!app) return FirstFinger.Done
        }
    }
}

/** Takes every event, before the children see it, until every pointer is up. */
private suspend fun AwaitPointerEventScope.swallowUntilUp() {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { it.consume() }
        if (event.changes.none { it.pressed }) return
    }
}
