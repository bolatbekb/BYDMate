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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.bydmate.app.ui.home.bricks.BrickBox
import com.bydmate.app.ui.home.bricks.BrickCard
import com.bydmate.app.ui.home.bricks.CellSize
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.home.bricks.dropCell
import com.bydmate.app.ui.home.bricks.handleWant
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.AnchoredSnap
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.label
import com.bydmate.bricks.CellRect
import com.bydmate.bricks.Corner
import com.bydmate.bricks.sizeOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** The wobble of a brick in edit mode: ±0.5°, 300 ms per half swing (ruling 18). */
private const val WOBBLE_DEG = 0.5f
private const val WOBBLE_HALF_MS = 300

/** In edit mode the brick's content is drawn this faint over a plain skin card, so the edit keys read. */
private const val CONTENT_ALPHA = 0.45f

/**
 * A corner handle: a [HANDLE_TOUCH] touch target whose outer corner stands [HANDLE_OVERHANG] past the
 * brick's corner (half the 12 dp gap, so it never reaches a neighbour's box), with a [HANDLE_DOT] dot
 * whose outer edge is at that same overhang. On a brick one cell wide or tall the target is
 * [HANDLE_TOUCH_SMALL] (ruling 12), so the four handles leave the middle of the edges to ✕ and ⚙.
 */
private val HANDLE_TOUCH = 40.dp
private val HANDLE_TOUCH_SMALL = 28.dp
private val HANDLE_OVERHANG = 6.dp
private val HANDLE_DOT = 16.dp
private val HANDLE_RING = 3.dp

/** The resize outline's fill, its colour at this alpha, and the text size of its label («3×2»). */
private const val OUTLINE_FILL_ALPHA = 0.12f
private val OUTLINE_LABEL = 44.sp

/**
 * One brick in edit mode at [box] (dp) of a grid of [cell] (dp): it wobbles; a drag moves it, with the
 * cells it would land on outlined ([canLand] green, else red); on release [onDrop] gets those cells
 * and says whether the brick moved there, else it slides back. While dragging, [onHover] gets the cells
 * the drag is over when they change (its own rect back on its own cells; null at the end, before the drop). The
 * brick stands shifted to [pushedTo] while a drag of another brick would push it there. A drag that starts on one of the four
 * corner handles resizes instead: the opposite corner (the anchor) stays, [snap] says which size the
 * outline shows for the cells the finger asks for (red when that want is blocked), and on release
 * [onResize] gets the shown size and the anchor if it differs from the brick's own. [content] is the brick itself, drawn at
 * [CONTENT_ALPHA] over a plain skin card, under a full-size cover that takes its taps; [chrome] (the
 * edit keys, which may stand a little past the brick's edge) is drawn over the cover.
 */
@Composable
@Suppress("LongParameterList", "LongMethod") // the brick, where it is, its rules, its push and its two layers
internal fun EditableBrick(
    brick: BrickInstance,
    box: BrickBox,
    cell: CellSize,
    canLand: (CellRect) -> Boolean,
    onDrop: (CellRect) -> Boolean,
    onHover: (CellRect?) -> Unit,
    pushedTo: CellRect?,
    snap: (anchor: Corner, wantW: Int, wantH: Int) -> AnchoredSnap,
    onResize: (BrickSize, anchor: Corner) -> Unit,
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
    val hoverNow by rememberUpdatedState(onHover)
    val hover = remember { HoverTrack() }
    val cellPx by rememberUpdatedState(CellSize(cell.w * density, cell.h * density))
    val shift = rememberPushShift(brick.rect, pushedTo, cellPx)
    val wobble = rememberWobble(brick.id)
    val p = SkinState.palette
    val resize = remember { ResizeState() }
    val snapNow by rememberUpdatedState(snap)
    val resizeNow by rememberUpdatedState(onResize)
    val measurer = rememberTextMeasurer(cacheSize = 3)
    val labelStyle = brickText(p.textPrimary, FontWeight.Bold).copy(fontSize = OUTLINE_LABEL)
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
        Modifier.offset(box.x.dp, box.y.dp).size(box.w.dp, box.h.dp)
            .zIndex(if (dragging || resize.handle != null) 1f else 0f)
            .drawWithContent {
                drawContent()
                val handle = resize.handle ?: return@drawWithContent
                val shown = resize.shown
                val color = when {
                    resize.blocked -> p.socRed
                    shown != sizeOf(rect) -> p.accentGreen
                    else -> p.textPrimary
                }
                val box = drawResizeOutline(rect, shown, handle.opposite, cellPx, color)
                val label = measurer.measure(shown.label, labelStyle.copy(color = color))
                drawText(label, topLeft = box.center - Offset(label.size.width / 2f, label.size.height / 2f))
            }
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
                val pushed = shift()
                translationX = held.x + back.value.x + pushed.x
                translationY = held.y + back.value.y + pushed.y
                rotationZ = if (dragging || resize.handle != null) 0f else wobble.value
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
                            val at = held + back.value
                            hover.at(dropCell(rect, at.x, at.y, cellPx), hoverNow)
                        },
                        onDragEnd = {
                            val from = rect
                            val at = held + back.value
                            val to = dropCell(from, at.x, at.y, cellPx)
                            // The preview goes in the same frame as the drop lands (or the brick slides back).
                            hover.end(hoverNow)
                            // The brick now stands on its new cells: keep it where the finger left it.
                            val rest = if (to != from && drop(to)) {
                                at - Offset((to.col - from.col) * cellPx.w, (to.row - from.row) * cellPx.h)
                            } else {
                                at
                            }
                            slideBack(rest)
                        },
                        onDragCancel = {
                            hover.end(hoverNow)
                            slideBack(held + back.value)
                        },
                    )
                },
            )
            chrome()
            val touch = if (brick.rect.w == 1 || brick.rect.h == 1) HANDLE_TOUCH_SMALL else HANDLE_TOUCH
            for (corner in Corner.entries) {
                ResizeHandle(
                    corner,
                    touch,
                    Modifier.pointerInput(corner) {
                        detectDragGestures(
                            onDragStart = {
                                resize.pull = Offset.Zero
                                resize.shown = sizeOf(rect) ?: BrickSize.S
                                resize.blocked = false
                                resize.handle = corner
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                resize.pull += amount
                                val (w, h) = handleWant(rect, corner, resize.pull.x, resize.pull.y, cellPx)
                                val r = snapNow(corner.opposite, w, h)
                                resize.shown = r.size
                                resize.blocked = r.blocked
                            },
                            onDragEnd = {
                                val shown = resize.shown
                                resize.handle = null
                                if (shown != sizeOf(rect)) resizeNow(shown, corner.opposite)
                            },
                            onDragCancel = { resize.handle = null },
                        )
                    },
                )
            }
        }
    }
}

/** A corner drag in progress: the [handle] held, the finger's [pull] so far, the size [shown], [blocked]. */
private class ResizeState {
    var handle by mutableStateOf<Corner?>(null)
    var pull = Offset.Zero
    var shown by mutableStateOf(BrickSize.S)
    var blocked by mutableStateOf(false)
}

/**
 * The outline of [rect] at [size] with its [anchor] corner kept, relative to the brick's own box (px of
 * [cell]): a filled, stroked card shape in [color]. Returns where it was drawn, for its label.
 */
private fun DrawScope.drawResizeOutline(
    rect: CellRect,
    size: BrickSize,
    anchor: Corner,
    cell: CellSize,
    color: Color,
): Rect {
    val gapW = rect.w * cell.w - this.size.width
    val gapH = rect.h * cell.h - this.size.height
    val at = Offset(
        if (anchor.left) 0f else (rect.w - size.w) * cell.w,
        if (anchor.top) 0f else (rect.h - size.h) * cell.h,
    )
    val w = size.w * cell.w - gapW
    val h = size.h * cell.h - gapH
    val radius = CornerRadius(12.dp.toPx())
    drawRoundRect(color.copy(alpha = OUTLINE_FILL_ALPHA), at, Size(w, h), radius)
    drawRoundRect(color, at, Size(w, h), radius, style = Stroke(3.dp.toPx()))
    return Rect(at, Size(w, h))
}

/**
 * One corner handle in the brick's box: a [touch] target at the [corner], [HANDLE_OVERHANG] past the
 * edge, carrying [modifier] (its drag); a solid accent dot ringed in the raised card colour on the corner.
 */
@Composable
private fun BoxScope.ResizeHandle(corner: Corner, touch: Dp, modifier: Modifier = Modifier) {
    val p = SkinState.palette
    val align = when (corner) {
        Corner.TOP_LEFT -> Alignment.TopStart
        Corner.TOP_RIGHT -> Alignment.TopEnd
        Corner.BOTTOM_LEFT -> Alignment.BottomStart
        Corner.BOTTOM_RIGHT -> Alignment.BottomEnd
    }
    val dx = if (corner.left) -HANDLE_OVERHANG else HANDLE_OVERHANG
    val dy = if (corner.top) -HANDLE_OVERHANG else HANDLE_OVERHANG
    val ring = p.cardSurfaceElevated.copy(alpha = 1f)
    Box(Modifier.align(align).offset(dx, dy).size(touch).then(modifier)) {
        Canvas(Modifier.align(align).size(HANDLE_DOT)) {
            drawCircle(ring)
            drawCircle(p.accentGreen, radius = size.minDimension / 2f - HANDLE_RING.toPx())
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
