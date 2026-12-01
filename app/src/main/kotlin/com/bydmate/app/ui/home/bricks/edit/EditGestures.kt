package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.IntSize

/**
 * A long press anywhere under this modifier, over the children's own taps and swipes: it watches the
 * pointer before them (the Initial pass) and takes nothing until the press is held for the long-press
 * timeout without moving past the touch slop. Then it fires [onLongPress] and takes every event up to
 * the release, so a key under the finger never clicks and the pager never swipes. A tap, a swipe or
 * an early release is left to the children untouched. A press that starts while not [enabled] is
 * ignored.
 *
 * A node rather than pointerInput(enabled): [onLongPress] usually turns [enabled] off (the editor
 * opens), and a restarted pointerInput would drop the press in the middle, letting its release reach
 * the key under the finger.
 */
fun Modifier.longPressAnywhere(enabled: Boolean, onLongPress: () -> Unit): Modifier =
    this then LongPressElement(enabled, onLongPress)

private data class LongPressElement(val enabled: Boolean, val onLongPress: () -> Unit) :
    ModifierNodeElement<LongPressNode>() {
    override fun create() = LongPressNode(enabled, onLongPress)

    override fun update(node: LongPressNode) {
        node.enabled = enabled
        node.onLongPress = onLongPress
    }
}

private class LongPressNode(var enabled: Boolean, var onLongPress: () -> Unit) :
    DelegatingNode(), PointerInputModifierNode {
    private val input = delegate(
        SuspendingPointerInputModifierNode {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (!enabled) return@awaitEachGesture
                val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    releasedOrMoved(down.id, down.position, viewConfiguration.touchSlop)
                }
                if (ended == null) {
                    onLongPress()
                    swallowUntilUp()
                }
            }
        },
    )

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) =
        input.onPointerEvent(pointerEvent, pass, bounds)

    override fun onCancelPointerInput() = input.onCancelPointerInput()
}

/** Waits until pointer [id] is released or moves more than [slop] from [start]; touches nothing. */
private suspend fun AwaitPointerEventScope.releasedOrMoved(id: PointerId, start: Offset, slop: Float): Boolean {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id } ?: return true
        if (!change.pressed || (change.position - start).getDistance() > slop) return true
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
