package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.BrickHistory
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.skin.withTnum
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.HistoryPoint
import com.bydmate.bricks.MetricDef
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.VIEW_BAR
import com.bydmate.bricks.VIEW_GAUGE
import com.bydmate.bricks.VIEW_GRAPH15
import com.bydmate.bricks.VIEW_GRAPH5
import com.bydmate.bricks.VIEW_GRAPH60
import com.bydmate.bricks.VIEW_NUMBER
import com.bydmate.bricks.VIEW_RING
import com.bydmate.bricks.singleViews
import kotlinx.coroutines.delay

/**
 * One metric in one of its single-brick views: a large number, a 5/15/60-minute graph, a gauge, a bar or
 * a ring. The metric is the brick's first; none, or one this car has not got, leaves a «—» card.
 */
@Composable
fun SingleValueBrick(instance: BrickInstance, values: Map<String, MetricValue?>) {
    val p = SkinState.palette
    val isPhev = LocalBricksPhev.current
    val s = instance.settings
    val key = s.metrics.firstOrNull()
    val def = key?.let(Metrics::byKey)?.takeIf { Metrics.available(it, isPhev, leopard5 = false) }
    Column(Modifier.fillMaxSize().brickCard().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (key == null || def == null) {
                BigValue(DASH, null, p.textMuted, Modifier.fillMaxSize())
            } else {
                SingleView(key, def, values[key], singleViewOf(def, s.views[key]), instance)
            }
        }
        Spacer(Modifier.height(4.dp))
        FitText(
            text = s.title ?: stringResource(if (def != null) metricLabelRes(def.key) else R.string.bricks_title_single),
            style = TextStyle(color = p.textMuted, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
            maxSize = 26f, minSize = 18f, modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The view a single brick draws [def] in: [want] when the metric has it, else the number. */
internal fun singleViewOf(def: MetricDef, want: String?): String =
    want?.takeIf { it in singleViews(def) } ?: VIEW_NUMBER

@Composable
private fun SingleView(key: String, def: MetricDef, v: MetricValue?, view: String, instance: BrickInstance) {
    val p = SkinState.palette
    val level = thresholdLevel(instance.settings.thresholds[key], v)
    val alert = when (level) {
        Level.ALARM -> p.socRed
        Level.WARN -> p.socYellow
        Level.OK -> null
    }
    val text = metricText(key, v)
    val sample = widestSample(def)?.let { metricText(key, it) }
    val fitTo = widerMask(splitValue(text).first, sample?.let { splitValue(it).first })
    val valueColor = alert ?: p.textPrimary
    val gaugeColor = alert ?: p.accentGreen
    val num = (v as? MetricValue.Num)?.v
    when (view) {
        VIEW_GRAPH5, VIEW_GRAPH15, VIEW_GRAPH60 -> Graph(key, graphMinutes(view), text, fitTo, valueColor, alert)
        VIEW_GAUGE, VIEW_RING -> {
            val gauge = view == VIEW_GAUGE
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Ring(
                    fraction = num?.let { def.fraction(it) },
                    color = gaugeColor, track = p.cardBorder,
                    modifier = Modifier.fillMaxHeight().aspectRatio(1f, true),
                    start = if (gauge) GAUGE_START else FULL_START,
                    sweep = if (gauge) GAUGE_SWEEP else FULL_SWEEP,
                )
                BigValue(
                    text, fitTo, valueColor,
                    Modifier.fillMaxHeight(if (gauge) 0.42f else 0.36f).aspectRatio(INNER_ASPECT, true),
                    center = true,
                )
            }
        }
        VIEW_BAR -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            BigValue(text, fitTo, valueColor, Modifier.fillMaxWidth().weight(1f))
            Spacer(Modifier.height(8.dp))
            Bar(def.span(v), gaugeColor, p.cardBorder, Modifier.fillMaxWidth().height(10.dp))
        }
        else -> BigValue(text, fitTo, valueColor, Modifier.fillMaxSize())
    }
}

private fun graphMinutes(view: String): Int = when (view) {
    VIEW_GRAPH5 -> 5
    VIEW_GRAPH15 -> 15
    else -> 60
}

/**
 * The last [minutes] of [key] from [BrickHistory], redrawn once a second while the screen is started:
 * the current value on top, the line under it; fewer than two values say «Копим данные…».
 */
@Composable
@Suppress("LongParameterList")
private fun Graph(key: String, minutes: Int, text: String, fitTo: String?, valueColor: Color, alert: Color?) {
    val p = SkinState.palette
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(TICK_MS)
            }
        }
    }
    val points = remember(key, minutes, now) { BrickHistory.buffer.window(key, now, minutes) }
    Column(Modifier.fillMaxSize()) {
        BigValue(text, fitTo, valueColor, Modifier.fillMaxWidth().weight(VALUE_WEIGHT))
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().weight(1f - VALUE_WEIGHT), contentAlignment = Alignment.Center) {
            if (points.count { it.v != null } < 2) {
                FitText(
                    text = stringResource(R.string.bricks_collecting),
                    style = TextStyle(color = p.textMuted, fontWeight = FontWeight.Medium),
                    maxSize = 24f, minSize = 18f, modifier = Modifier,
                )
            } else {
                GraphLine(points, now, minutes, p.accentGreen, alert ?: p.accentGreen, p.cardBorder)
            }
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun GraphLine(
    points: List<HistoryPoint>,
    now: Long,
    minutes: Int,
    line: Color,
    last: Color,
    grid: Color,
) {
    Canvas(Modifier.fillMaxSize()) {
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
    }
}

/**
 * [text] as large as the space allows: the number big, its unit smaller beside it, sized to [fitTo] (the
 * widest the number gets) so it holds still as digits come and go.
 */
@Composable
private fun BigValue(text: String, fitTo: String?, color: Color, modifier: Modifier, center: Boolean = false) {
    val (number, unit) = splitValue(text)
    BoxWithConstraints(modifier, contentAlignment = if (center) Alignment.Center else Alignment.CenterStart) {
        val max = sizeFor(maxHeight)
        val unitPad = (maxHeight * 0.04f).coerceAtMost(8.dp)
        val style = TextStyle(color = color, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp).withTnum()
        Row(verticalAlignment = Alignment.Bottom) {
            FitText(
                text = AnnotatedString(number), style = style, maxSize = max, minSize = minOf(max, MIN_SP / K),
                modifier = Modifier.weight(1f, fill = false), fitTo = fitTo?.let(::AnnotatedString),
            )
            if (unit.isNotEmpty()) {
                val u = max * UNIT_RATIO
                FitText(
                    text = unit,
                    style = TextStyle(color = color.copy(alpha = 0.75f), fontWeight = FontWeight.SemiBold),
                    maxSize = u, minSize = minOf(u, MIN_SP / K),
                    modifier = Modifier.padding(bottom = unitPad),
                )
            }
        }
    }
}

/** The font size (FitText units) for a line [height] tall. */
private fun sizeFor(height: Dp): Float = (height.value / LINE_FACTOR).coerceIn(MIN_SP, MAX_SP) / K

private const val DASH = "—"
private const val TICK_MS = 1000L
private const val VALUE_WEIGHT = 0.38f
private const val LINE_FACTOR = 1.25f
private const val MIN_SP = 12f
private const val MAX_SP = 120f
private const val UNIT_RATIO = 0.42f
private const val INNER_ASPECT = 2.2f
private const val GAUGE_START = 150f
private const val GAUGE_SWEEP = 240f
private const val FULL_START = -90f
private const val FULL_SWEEP = 360f
