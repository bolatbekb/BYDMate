package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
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

/**
 * The last [minutes] of [key] from [BrickHistory] as a line. The tick and the buffer are read inside the
 * draw lambda, so each second only drawing runs, not composition. Fewer than two values draw nothing.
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
) {
    val tick = rememberGraphTick()
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val now = tick.value
        val points = BrickHistory.buffer.window(key, now, minutes)
        if (points.count { it.v != null } < 2) return@Canvas
        val stroke = 2.5.dp.toPx()
        val dot = 4.dp.toPx()
        // Room for the stroke and the end dot, so neither is cut at the edges.
        val pad = dot
        val w = size.width - 2 * pad
        val h = size.height - 2 * pad
        drawLine(grid, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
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
        if (showRange) {
            windowRange(points)?.let { (lo, hi) ->
                val style = TextStyle(color = grid, fontSize = RANGE_SP.sp)
                drawText(measurer, rangeText(hi), Offset(pad, 0f), style)
                val low = measurer.measure(rangeText(lo), style)
                drawText(low, topLeft = Offset(pad, size.height - low.size.height))
            }
        }
    }
}

private fun rangeText(v: Double): String =
    if (v == Math.rint(v) && kotlin.math.abs(v) < RANGE_INT_MAX) v.toLong().toString() else "%.1f".format(v)

private const val TICK_MS = 1000L
private const val RANGE_SP = 11
private const val RANGE_INT_MAX = 1e9
