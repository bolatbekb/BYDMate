package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.bydmate.app.ui.home.bricks.BrickBox
import com.bydmate.app.ui.home.bricks.BrickCard
import com.bydmate.app.ui.home.bricks.CellSize
import com.bydmate.app.ui.home.bricks.dropCell
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.CellRect
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** The wobble of a brick in edit mode: ±0.5°, 300 ms per half swing (ruling 18). */
private const val WOBBLE_DEG = 0.5f
private const val WOBBLE_HALF_MS = 300

/** In edit mode the brick's content is drawn this faint over a plain skin card, so the edit keys read. */
private const val CONTENT_ALPHA = 0.45f

/**
 * One brick in edit mode at [box] (dp) of a grid of [cell] (dp): it wobbles; a drag moves it, with the
 * cells it would land on outlined ([canLand] green, else red); on release [onDrop] gets those cells
 * and says whether the brick moved there, else it slides back. [content] is the brick itself, drawn at
 * [CONTENT_ALPHA] over a plain skin card, under a full-size cover that takes its taps; [chrome] (the
 * edit keys, which may stand a little past the brick's edge) is drawn over the cover.
 */
@Composable
@Suppress("LongParameterList") // the brick, where it is, its two rules and its two layers
internal fun EditableBrick(
    brick: BrickInstance,
    box: BrickBox,
    cell: CellSize,
    canLand: (CellRect) -> Boolean,
    onDrop: (CellRect) -> Boolean,
    content: @Composable () -> Unit,
    chrome: @Composable () -> Unit,
) {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    // The finger's offset is plain state, set at once on every move, so the drop reads the last one;
    // only the slide back after the release is animated ([back]). The brick stands at their sum.
    var held by remember { mutableStateOf(Offset.Zero) }
    val back = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var dragging by remember { mutableStateOf(false) }
    val rect by rememberUpdatedState(brick.rect)
    val land by rememberUpdatedState(canLand)
    val drop by rememberUpdatedState(onDrop)
    val cellPx by rememberUpdatedState(CellSize(cell.w * density, cell.h * density))
    val wobble = rememberWobble(brick.id)
    val p = SkinState.palette
    // Hands [rest] from the finger to the animation in one frame, then slides the brick home.
    fun slideBack(rest: Offset) {
        dragging = false
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            back.snapTo(rest)
            held = Offset.Zero
            back.animateTo(Offset.Zero)
        }
    }

    Box(
        Modifier.offset(box.x.dp, box.y.dp).size(box.w.dp, box.h.dp).zIndex(if (dragging) 1f else 0f)
            .drawBehind {
                if (!dragging) return@drawBehind
                // The target cells, relative to where the brick stands; the outline may go past its box.
                val at = held + back.value
                val to = dropCell(rect, at.x, at.y, cellPx)
                val color = if (land(to)) p.accentGreen else p.socRed
                val stroke = 3.dp.toPx()
                drawRoundRect(
                    color = color,
                    topLeft = Offset((to.col - rect.col) * cellPx.w, (to.row - rect.row) * cellPx.h),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(stroke),
                )
            },
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationX = held.x + back.value.x
                translationY = held.y + back.value.y
                rotationZ = if (dragging) 0f else wobble.value
            },
        ) {
            BrickCard {}
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = CONTENT_ALPHA }) { content() }
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = {
                            // A brick still sliding back is caught where it is: the slide stops, the finger adds to it.
                            held = Offset.Zero
                            scope.launch(start = CoroutineStart.UNDISPATCHED) { back.stop() }
                            dragging = true
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            held += amount
                        },
                        onDragEnd = {
                            val from = rect
                            val at = held + back.value
                            val to = dropCell(from, at.x, at.y, cellPx)
                            // The brick now stands on its new cells: keep it where the finger left it.
                            val rest = if (to != from && drop(to)) {
                                at - Offset((to.col - from.col) * cellPx.w, (to.row - from.row) * cellPx.h)
                            } else {
                                at
                            }
                            slideBack(rest)
                        },
                        onDragCancel = { slideBack(held + back.value) },
                    )
                },
            )
            chrome()
        }
    }
}

/** The brick's swing angle, its phase taken from [id] so neighbours do not swing in step. */
@Composable
private fun rememberWobble(id: String) = rememberInfiniteTransition(label = "wobble").animateFloat(
    initialValue = -WOBBLE_DEG,
    targetValue = WOBBLE_DEG,
    animationSpec = infiniteRepeatable(
        animation = tween(WOBBLE_HALF_MS, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
        initialStartOffset = StartOffset(Math.floorMod(id.hashCode(), 2 * WOBBLE_HALF_MS)),
    ),
    label = "wobbleDeg",
)
