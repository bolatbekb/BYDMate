package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.app.fork.bricks.BrickHistory
import kotlinx.coroutines.delay

/** Wall-clock ms, updated every second while the screen is STARTED. Read it in a draw phase, not in composition. */
@Composable
internal fun rememberGraphTick(): State<Long> {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now.longValue = System.currentTimeMillis()
                delay(TICK_MS)
            }
        }
    }
    return now
}

/** Whether the last [minutes] of [key] hold two values or more: recomposes when that flips, not every [tick]. */
@Composable
internal fun rememberEnoughPoints(key: String, minutes: Int, tick: State<Long>): State<Boolean> =
    remember(key, minutes, tick) {
        derivedStateOf { BrickHistory.buffer.window(key, tick.value, minutes).count { it.v != null } >= 2 }
    }

/**
 * The last [minutes] of [key] from [BrickHistory] as a line. The tick and the buffer are read inside the
 * draw lambda, so each second only drawing runs, not composition. Fewer than two values draw nothing.
 * [showRange] writes the window's highest and lowest value at the right edge, as [metricText] writes them,
 * in [rangeColor]. [tick] lets a caller that already runs one share it.
 */
@Composable
@Suppress("LongParameterList")
internal fun Sparkline(
    key: String,
    minutes: Int,
    line: Color,
    last: Color,
    grid: Color,
    modifier: Modifier,
    showRange: Boolean = false,
    rangeColor: Color = grid,
    tick: State<Long> = rememberGraphTick(),
) {
    val measurer = rememberTextMeasurer()
    val numberText = rememberNumberText(key)
    val rangeStyle = brickText(rangeColor, FontWeight.Medium).copy(fontSize = RANGE_SP.sp)
    Canvas(modifier) {
        val now = tick.value
        val points = BrickHistory.buffer.window(key, now, minutes)
        if (points.count { it.v != null } < 2) return@Canvas
        val stroke = 2.5.dp.toPx()
        val dot = 4.dp.toPx()
        // Room for the stroke and the end dot, so neither is cut at the edges.
        val pad = dot
        val range = if (showRange) windowRange(points) else null
        val hiText = range?.let { measurer.measure(numberText(it.second), rangeStyle) }
        val loText = range?.let { measurer.measure(numberText(it.first), rangeStyle) }
        // The labels take a strip at the right edge; the line stops short of it.
        val labelW = maxOf(hiText?.size?.width ?: 0, loText?.size?.width ?: 0).toFloat()
        val gap = if (labelW > 0f) RANGE_GAP.dp.toPx() else 0f
        val w = (size.width - 2 * pad - labelW - gap).coerceAtLeast(1f)
        val h = size.height - 2 * pad
        drawLine(grid, Offset(0f, size.height - 0.5f), Offset(pad + w + pad, size.height - 0.5f), 1.dp.toPx())
        val segs = graphSegments(points, now, minutes, w, h)
        for (seg in segs) {
            if (seg.size == 1) {
                drawCircle(line, stroke, Offset(pad + seg[0].x, pad + seg[0].y))
                continue
            }
            val path = Path()
            seg.forEachIndexed { i, g ->
                if (i == 0) path.moveTo(pad + g.x, pad + g.y) else path.lineTo(pad + g.x, pad + g.y)
            }
            drawPath(path, line, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        segs.lastOrNull()?.lastOrNull()?.let { drawCircle(last, dot, Offset(pad + it.x, pad + it.y)) }
        if (hiText != null && loText != null) {
            drawText(hiText, topLeft = Offset(size.width - hiText.size.width, 0f))
            drawText(loText, topLeft = Offset(size.width - loText.size.width, size.height - loText.size.height))
        }
    }
}

private const val TICK_MS = 1000L
private const val RANGE_SP = 11
private const val RANGE_GAP = 6
