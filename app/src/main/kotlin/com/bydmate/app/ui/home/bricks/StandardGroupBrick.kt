@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // Level is a small helper type; the file is the brick, split into small pure helpers

package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.BrickTypeSpec
import com.bydmate.bricks.MetricDef
import com.bydmate.bricks.MetricKind
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.SizedLayout
import com.bydmate.bricks.shape
import com.bydmate.bricks.Thresholds
import com.bydmate.bricks.VIEW_BAR
import com.bydmate.bricks.VIEW_RING
import com.bydmate.bricks.enabledKeys
import com.bydmate.bricks.graphMinutes
import com.bydmate.bricks.groupView
import com.bydmate.bricks.isGraphView
import com.bydmate.bricks.sizeOf
import com.bydmate.bricks.sizePlan
import com.bydmate.bricks.sizedLayout
import kotlin.math.abs
import kotlin.math.pow

/** How far past its thresholds a value is. */
internal enum class Level { OK, WARN, ALARM }

/**
 * [v] against [t]: past `alarm` is [Level.ALARM], past `warn` is [Level.WARN] ("past" is above, or
 * below when `above` is false). A range is judged by its far end.
 */
internal fun thresholdLevel(t: Thresholds?, v: MetricValue?): Level {
    if (t == null) return Level.OK
    val x = when (v) {
        is MetricValue.Num -> v.v
        is MetricValue.Span -> (if (t.above) v.max else v.min) ?: v.avg
        else -> null
    } ?: return Level.OK
    fun past(limit: Double?) = limit != null && if (t.above) x >= limit else x <= limit
    return when {
        past(t.alarm) -> Level.ALARM
        past(t.warn) -> Level.WARN
        else -> Level.OK
    }
}

/**
 * A value of [def] as wide as it usually gets: as many integer digits as its scale ends (3 without a
 * scale), negative when the scale goes below zero. Null for states, whose text is a word.
 */
internal fun widestSample(def: MetricDef): MetricValue? {
    val lo = def.scaleMin
    val hi = def.scaleMax
    val digits = if (lo != null && hi != null) {
        maxOf(abs(lo), abs(hi)).toLong().toString().length
    } else {
        DEFAULT_DIGITS
    }
    val w = (10.0.pow(digits) - 1) * (if (lo != null && lo < 0) -1 else 1)
    return when (def.kind) {
        MetricKind.NUMBER -> MetricValue.Num(w)
        MetricKind.SPAN -> MetricValue.Span(w, null, w)
        MetricKind.STATE -> null
    }
}

/** [s] with every digit as 0: with tabular digits, as wide as any number of its shape. */
internal fun digitMask(s: String): String = s.map { if (it.isDigit()) '0' else it }.joinToString("")

/** What to fit the size to: the wider (in characters) of [text] and [template], digits masked; null for a word. */
internal fun widerMask(text: String, template: String?): String? {
    if (template == null) return null
    val a = digitMask(template)
    val b = digitMask(text)
    return if (b.length > a.length) b else a
}

/** Where [x] sits on [def]'s scale, 0..1. */
internal fun MetricDef.fraction(x: Double): Float {
    val lo = scaleMin ?: return 0f
    val hi = scaleMax ?: return 0f
    if (hi <= lo) return 0f
    return ((x - lo) / (hi - lo)).toFloat().coerceIn(0f, 1f)
}

/** The filled part of a bar for [v]: from..to, or null when there is nothing to show. */
internal fun MetricDef.span(v: MetricValue?): Pair<Float, Float>? = when (v) {
    is MetricValue.Num -> 0f to fraction(v.v)
    is MetricValue.Span -> {
        val a = v.min ?: v.avg
        val b = v.max ?: v.avg
        if (a == null || b == null) null else fraction(a) to fraction(b)
    }
    else -> null
}

/**
 * A metric group (battery, climate, trip, PHEV) in the standard design, by its size (ruling 7). At 1×1
 * the type's icon over the hero's value; at 2×1 and 3×1 one line (label, hero, then at 3×1 a small value
 * or a sparkline). Larger: the title, one hero metric large, maybe a full-width graph strip (at 3×4 and
 * 4×4 below the small cells), the rest small in a grid. What does not fit is counted in a «+N» tag.
 */
@Composable
fun StandardGroupBrick(instance: BrickInstance, spec: BrickTypeSpec, values: Map<String, MetricValue?>) {
    val isPhev = LocalBricksPhev.current
    val s = instance.settings
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val enabled = remember(s, spec, isPhev) { enabledKeys(s, spec, isPhev) }
    // One ticker for every graph of the brick (strip and cells), only when the brick draws a graph.
    val tick = if (enabled.any { isGraphView(groupView(s, spec, it, size)) }) rememberGraphTick() else null
    val compact = size.shape == SizeShape.TINY || size.shape == SizeShape.ROW
    BrickCard {
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(horizontal = if (compact) 12.dp else 18.dp, vertical = if (compact) 8.dp else 14.dp),
        ) {
            val maxColumns = columnsFor(maxWidth.value, sizePlan(size, hasGraph = false).columns)
            val lay = remember(enabled, s, spec, size, maxColumns) {
                sizedLayout(enabled, s.hero, size, { groupView(s, spec, it, size) }, maxColumns)
            }
            when (size.shape) {
                SizeShape.TINY -> TinyGroup(instance.typeId, lay, values, s, maxHeight.value)
                SizeShape.ROW -> RowGroup(lay, lay.graph?.let { groupView(s, spec, it, size) }, values, s, maxHeight.value, tick)
                else -> Column(Modifier.fillMaxSize()) {
                    BrickHeader(s.title ?: stringResource(brickTitleRes(instance.typeId)), lay.hidden)
                    Spacer(Modifier.height(6.dp))
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        GroupRows(lay, size, maxHeight.value, values, s, spec, tick)
                    }
                }
            }
        }
    }
}

/** 1×1: the type's line icon (ruling 11) over the hero's value; no title, no «+N». */
@Composable
private fun TinyGroup(typeId: String, lay: SizedLayout, values: Map<String, MetricValue?>, s: BrickSettings, totalDp: Float) {
    val p = SkinState.palette
    val hero = lay.hero
    val v = hero?.let { values[it] }
    val text = hero?.let { metricText(it, v) } ?: DASH
    val fitTo = hero?.let { k -> Metrics.byKey(k)?.let(::widestSample)?.let { widerMask(text, metricText(k, it)) } }
    val valueDp = totalDp * (1f - TINY_ICON_SHARE)
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            painterResource(brickIconRes(typeId, null)), contentDescription = null, tint = p.accentGreen,
            modifier = Modifier.fillMaxWidth().weight(TINY_ICON_SHARE).padding(bottom = 2.dp),
        )
        Box(Modifier.fillMaxWidth().weight(1f - TINY_ICON_SHARE), contentAlignment = Alignment.Center) {
            ValueText(
                text, fitTo, alertColor(hero?.let { s.thresholds[it] }, v) ?: p.textPrimary,
                lineFonts(valueDp), hero = true, Modifier,
            )
        }
    }
}

/**
 * 2×1 and 3×1: one line: the caption (else the hero's label) at the left, the hero's value; at 3×1 then
 * the graph metric's sparkline on the brick's [tick], or else the first small value.
 */
@Composable
@Suppress("LongParameterList")
private fun RowGroup(
    lay: SizedLayout,
    graphView: String?,
    values: Map<String, MetricValue?>,
    s: BrickSettings,
    totalDp: Float,
    tick: State<Long>?,
) {
    val p = SkinState.palette
    val hero = lay.hero
    val f = lineFonts(totalDp)
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        val label = s.title ?: hero?.let { stringResource(metricLabelRes(it)) }
        if (label != null) {
            FitText(
                text = label,
                style = brickText(p.textMuted, FontWeight.Medium),
                maxSize = f.labelSp / K, minSize = MIN_LINE_LABEL / K, modifier = Modifier.weight(ROW_LABEL_WEIGHT),
            )
            Spacer(Modifier.width(10.dp))
        }
        RowValue(hero, values, s, f, Modifier.weight(ROW_VALUE_WEIGHT))
        val graph = lay.graph
        val small = lay.small.firstOrNull()
        if (graph != null && tick != null) {
            Spacer(Modifier.width(10.dp))
            val alert = alertColor(s.thresholds[graph], values[graph])
            Sparkline(
                graph, graphMinutes(graphView ?: ""), p.accentGreen, alert ?: p.accentGreen, p.cardBorder,
                Modifier.weight(ROW_VALUE_WEIGHT).fillMaxHeight().padding(vertical = 4.dp), tick = tick,
            )
        } else if (small != null) {
            Spacer(Modifier.width(10.dp))
            RowValue(small, values, s, lineFonts(totalDp * SMALL_RATIO), Modifier.weight(ROW_VALUE_WEIGHT))
        }
    }
}

@Composable
private fun RowValue(key: String?, values: Map<String, MetricValue?>, s: BrickSettings, f: CellFonts, modifier: Modifier) {
    val p = SkinState.palette
    val v = key?.let { values[it] }
    val text = key?.let { metricText(it, v) } ?: DASH
    val fitTo = key?.let { k -> Metrics.byKey(k)?.let(::widestSample)?.let { widerMask(text, metricText(k, it)) } }
    ValueText(text, fitTo, alertColor(key?.let { s.thresholds[it] }, v) ?: p.textPrimary, f, hero = true, modifier)
}

/** The fonts of a one-line value [heightDp] tall: the value fills the line, the label is about half of it. */
private fun lineFonts(heightDp: Float): CellFonts {
    val value = (heightDp / LINE_FACTOR).coerceIn(MIN_LINE_VALUE, LINE_VALUE_MAX)
    val label = (value * LINE_LABEL_RATIO).coerceIn(MIN_LINE_LABEL, LINE_LABEL_MAX * K)
    return CellFonts(label, value, MIN_LINE_VALUE)
}

/**
 * The hero, the graph strip and the rows of small cells, each as tall as [rowSplit] gives out of [totalDp];
 * with [SizedLayout.graphLast] the strip goes under the small rows.
 */
@Composable
@Suppress("LongParameterList")
private fun GroupRows(
    lay: SizedLayout,
    size: BrickSize,
    totalDp: Float,
    values: Map<String, MetricValue?>,
    s: BrickSettings,
    spec: BrickTypeSpec,
    tick: State<Long>?,
) {
    val split = rowSplit(totalDp, size, lay.graph != null)
    Column(Modifier.fillMaxSize()) {
        val hero = lay.hero
        if (hero != null) {
            MetricCell(
                hero, values[hero], groupView(s, spec, hero, size), s.thresholds[hero], hero = true,
                heightDp = split.hero, tick = tick, modifier = Modifier.fillMaxWidth().height(split.hero.dp),
            )
        }
        val graph = lay.graph
        val strip: @Composable () -> Unit = {
            if (graph != null && tick != null) {
                GraphStrip(
                    graph, values[graph], groupView(s, spec, graph, size), s.thresholds[graph],
                    Modifier.fillMaxWidth().height(split.graph.dp).padding(top = ROW_GAP), tick,
                )
            }
        }
        if (!lay.graphLast) strip()
        for (keys in lay.small.chunked(lay.columns)) {
            Row(
                Modifier.fillMaxWidth().height(split.small.dp).padding(top = ROW_GAP),
                horizontalArrangement = Arrangement.spacedBy(COL_GAP),
            ) {
                for (key in keys) {
                    MetricCell(
                        key, values[key], groupView(s, spec, key, size), s.thresholds[key], hero = false,
                        heightDp = split.small - ROW_GAP.value, tick = tick, modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                repeat(lay.columns - keys.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (lay.graphLast) strip()
    }
}

@Composable
private fun BrickHeader(title: String, hidden: Int) {
    val p = SkinState.palette
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).background(p.accentGreen, CircleShape))
        Spacer(Modifier.width(8.dp))
        FitText(
            text = title,
            style = brickText(p.textSecondary, FontWeight.SemiBold, 0.4.sp),
            maxSize = 28f, minSize = 20f, modifier = Modifier.weight(1f),
        )
        if (hidden > 0) {
            Box(
                Modifier.background(p.cardBorder.copy(alpha = 0.7f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                val plus = stringResource(R.string.bricks_plus_n, hidden)
                FitText(
                    text = plus,
                    style = brickNumber(plus, PLUS_MAX, p.textSecondary, hero = false),
                    maxSize = PLUS_MAX, minSize = 18f, modifier = Modifier,
                )
            }
        }
    }
}

/** The colour a value past its thresholds takes: red past the alarm, yellow past the warning, else null. */
@Composable
private fun alertColor(thresholds: Thresholds?, v: MetricValue?): Color? {
    val p = SkinState.palette
    return when (thresholdLevel(thresholds, v)) {
        Level.ALARM -> p.socRed
        Level.WARN -> p.socYellow
        Level.OK -> null
    }
}

/**
 * One metric in a cell [heightDp] tall: its label with the value right under it, in the fonts
 * [cellFonts] gives the cell (the value shrinks to fit the width, never below the label), with a bar
 * under it, a ring beside it, or for a graph view a sparkline under it on the brick's [tick] (fewer than
 * two values say «Копим данные…»).
 */
@Composable
@Suppress("LongParameterList")
private fun MetricCell(
    key: String,
    v: MetricValue?,
    view: String,
    thresholds: Thresholds?,
    hero: Boolean,
    heightDp: Float,
    tick: State<Long>?,
    modifier: Modifier,
) {
    val p = SkinState.palette
    val def = Metrics.byKey(key)
    val alert = alertColor(thresholds, v)
    val gaugeColor = alert ?: p.accentGreen
    val text = metricText(key, v)
    val sample = def?.let(::widestSample)
    val fitTo = widerMask(text, sample?.let { metricText(key, it) })
    val graph = isGraphView(view) && def != null && tick != null
    // A graph cell keeps the row's label size; only its value and line share the height under the label.
    val f = if (graph) graphCellFonts(heightDp, hero) else cellFonts(heightDp, hero)
    val labelH = (f.labelSp * LINE_FACTOR).dp
    val barH = if (hero) 8.dp else 5.dp
    val bar = view == VIEW_BAR && def != null
    val valueH = (heightDp.dp - labelH).coerceAtLeast(0.dp)
    val valueColor = alert ?: p.textPrimary
    Column(modifier) {
        FitText(
            text = stringResource(metricLabelRes(key)),
            style = brickText(p.textMuted, FontWeight.Medium),
            maxSize = f.labelSp / K, minSize = f.labelSp / K, modifier = Modifier.fillMaxWidth(),
        )
        when {
            view == VIEW_RING && def != null ->
                Row(Modifier.fillMaxWidth().height(valueH), verticalAlignment = Alignment.CenterVertically) {
                    Ring(
                        fraction = (v as? MetricValue.Num)?.let { def.fraction(it.v) },
                        color = gaugeColor, track = p.cardBorder,
                        modifier = Modifier.fillMaxHeight().padding(vertical = 4.dp).aspectRatio(1f, true),
                    )
                    Spacer(Modifier.width(12.dp))
                    ValueText(text, fitTo, valueColor, f, hero, Modifier.weight(1f))
                }
            graph && tick != null -> {
                ValueText(text, fitTo, valueColor, f, hero, Modifier.fillMaxWidth())
                GraphCellLine(key, graphMinutes(view), gaugeColor, f.labelSp, tick)
            }
            else -> {
                ValueText(text, fitTo, valueColor, f, hero, Modifier.fillMaxWidth())
                if (bar) {
                    Spacer(Modifier.height(6.dp))
                    Bar(def.span(v), gaugeColor, p.cardBorder, Modifier.fillMaxWidth().height(barH))
                }
            }
        }
    }
}

/** The line of a graph cell, filling the rest of the cell's column; fewer than two values say «Копим данные…». */
@Composable
private fun ColumnScope.GraphCellLine(key: String, minutes: Int, color: Color, labelSp: Float, tick: State<Long>) {
    val p = SkinState.palette
    val enough by rememberEnoughPoints(key, minutes, tick)
    Box(Modifier.fillMaxWidth().weight(1f).padding(top = 2.dp), contentAlignment = Alignment.Center) {
        if (!enough) {
            FitText(
                text = stringResource(R.string.bricks_collecting),
                style = brickText(p.textMuted, FontWeight.Medium),
                maxSize = labelSp / K, minSize = labelSp / K, modifier = Modifier,
            )
        } else {
            Sparkline(key, minutes, p.accentGreen, color, p.cardBorder, Modifier.fillMaxSize(), tick = tick)
        }
    }
}

/**
 * The full-width graph strip of an L group: the label and the current value on one line, the last
 * [graphMinutes] of the metric filling the rest; fewer than two values say «Копим данные…».
 */
@Composable
@Suppress("LongParameterList")
private fun GraphStrip(
    key: String,
    v: MetricValue?,
    view: String,
    thresholds: Thresholds?,
    modifier: Modifier,
    tick: State<Long>,
) {
    val p = SkinState.palette
    val minutes = graphMinutes(view)
    val alert = alertColor(thresholds, v)
    val text = metricText(key, v)
    val enough by rememberEnoughPoints(key, minutes, tick)
    BoxWithConstraints(modifier) {
        val lineDp = maxHeight.value * STRIP_LINE_SHARE
        val f = cellFonts(lineDp, hero = false)
        val valueSp = (lineDp / LINE_FACTOR).coerceIn(f.minValueSp, STRIP_VALUE_MAX)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(lineDp.dp), verticalAlignment = Alignment.CenterVertically) {
                FitText(
                    text = stringResource(metricLabelRes(key)),
                    style = brickText(p.textMuted, FontWeight.Medium),
                    maxSize = f.labelSp / K, minSize = f.labelSp / K, modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                FitText(
                    text = text,
                    style = brickNumber(text, valueSp / K, alert ?: p.textPrimary, hero = false),
                    maxSize = valueSp / K, minSize = f.minValueSp / K, modifier = Modifier,
                )
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                if (!enough) {
                    FitText(
                        text = stringResource(R.string.bricks_collecting),
                        style = brickText(p.textMuted, FontWeight.Medium),
                        maxSize = f.labelSp / K, minSize = f.labelSp / K, modifier = Modifier,
                    )
                } else {
                    Sparkline(
                        key, minutes, p.accentGreen, alert ?: p.accentGreen, p.cardBorder, Modifier.fillMaxSize(),
                        tick = tick,
                    )
                }
            }
        }
    }
}

/**
 * The value in the cell's fonts [f]: as large as the cell allows, shrunk to fit the width down to the
 * cell's least, never wrapped. The size is fitted to [fitTo] (the widest the value gets), so it holds
 * still as digits come and go. The font is the skin's numeric one (brickNumber), the digits tabular.
 */
@Composable
@Suppress("LongParameterList")
private fun ValueText(text: String, fitTo: String?, color: Color, f: CellFonts, hero: Boolean, modifier: Modifier) {
    val max = f.valueSp / K
    val style = brickNumber(
        text, max, color,
        hero = hero,
        letterSpacing = if (hero) (-0.5).sp else 0.sp,
    )
    FitText(
        text = AnnotatedString(text), style = style, maxSize = max, minSize = f.minValueSp / K,
        modifier = modifier, fitTo = fitTo?.let(::AnnotatedString),
    )
}

@Composable
internal fun Bar(span: Pair<Float, Float>?, color: Color, track: Color, modifier: Modifier) {
    Canvas(modifier) {
        val r = CornerRadius(size.height / 2f)
        drawRoundRect(track, cornerRadius = r)
        val (a, b) = span ?: return@Canvas
        val from = minOf(a, b) * size.width
        val to = maxOf(a, b) * size.width
        val w = maxOf(to - from, size.height)
        drawRoundRect(color, topLeft = Offset(from.coerceAtMost(size.width - w), 0f), size = Size(w, size.height), cornerRadius = r)
    }
}

/** An arc track from [start] through [sweep] degrees, filled for [fraction] of it. */
@Composable
@Suppress("LongParameterList")
internal fun Ring(
    fraction: Float?,
    color: Color,
    track: Color,
    modifier: Modifier,
    start: Float = RING_START,
    sweep: Float = RING_SWEEP,
) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.12f
        val inset = stroke / 2f
        val box = Size(size.width - stroke, size.height - stroke)
        val tl = Offset(inset, inset)
        drawArc(track, start, sweep, false, tl, box, style = Stroke(stroke, cap = StrokeCap.Round))
        if (fraction != null && fraction > 0f) {
            drawArc(color, start, sweep * fraction, false, tl, box, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

/** A line of text is about this much taller than its font size. */
private const val LINE_FACTOR = 1.25f

/** Largest size (mockup px) of the «+N» tag. */
private const val PLUS_MAX = 24f
private val ROW_GAP = 6.dp
private val COL_GAP = 16.dp

/** Share of the graph strip's height its label-and-value line takes, and the line's largest value (sp). */
private const val STRIP_LINE_SHARE = 0.34f
private const val STRIP_VALUE_MAX = 30f
private const val DEFAULT_DIGITS = 3
private const val DASH = "—"

/** 1×1: the icon's share of the height; the value takes the rest. */
private const val TINY_ICON_SHARE = 0.4f

/** One-line sizes: the label's and each value's share of the width, and the small value's line height share. */
private const val ROW_LABEL_WEIGHT = 0.8f
private const val ROW_VALUE_WEIGHT = 1f
private const val SMALL_RATIO = 0.7f

/** One-line fonts (sp): the value's least and largest size, the label against the value. */
private const val MIN_LINE_VALUE = 12f
private const val LINE_VALUE_MAX = 56f
private const val LINE_LABEL_RATIO = 0.5f
private const val MIN_LINE_LABEL = 10f
private const val LINE_LABEL_MAX = 22f
private const val RING_START = 135f
private const val RING_SWEEP = 270f
