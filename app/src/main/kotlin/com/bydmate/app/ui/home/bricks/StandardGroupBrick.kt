@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // Level is a small helper type; the file is the brick, split into small pure helpers

package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.BrickTypeSpec
import com.bydmate.bricks.MetricDef
import com.bydmate.bricks.MetricKind
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.Thresholds
import com.bydmate.bricks.VIEW_BAR
import com.bydmate.bricks.VIEW_NUMBER
import com.bydmate.bricks.VIEW_RING
import com.bydmate.bricks.autoLayout
import com.bydmate.bricks.groupViews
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

/** The view a metric is drawn in: its setting when the group design has it, else the number. */
internal fun viewOf(key: String, settings: BrickSettings): String {
    val def = Metrics.byKey(key) ?: return VIEW_NUMBER
    val want = settings.views[key] ?: return VIEW_NUMBER
    return if (want in groupViews(def) && def.scaleMin != null && def.scaleMax != null) want else VIEW_NUMBER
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
 * A metric group (battery, climate, trip, PHEV) in the standard design: the title, one hero metric
 * large, the rest small in a grid. What does not fit is counted in a «+N» tag.
 */
@Composable
fun StandardGroupBrick(instance: BrickInstance, spec: BrickTypeSpec, values: Map<String, MetricValue?>) {
    val isPhev = LocalBricksPhev.current
    val s = instance.settings
    val lay = remember(instance, spec, isPhev) {
        autoLayout(enabledMetrics(instance, spec, isPhev), s.hero, instance.rect.w, instance.rect.h)
    }
    BrickCard {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
            BrickHeader(s.title ?: stringResource(brickTitleRes(instance.typeId)), lay.hidden)
            Spacer(Modifier.height(6.dp))
            // Rows are sized by the brick's grid rows, not stretched over what is left: the hero of every
            // brick of one height gets the same row (so the same size), small cells one row each, top down.
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val row = maxHeight / maxOf(1, instance.rect.h)
                Column(Modifier.fillMaxSize()) {
                    val hero = lay.hero
                    if (hero != null) {
                        val h = row * lay.heroRows
                        MetricCell(
                            hero, values[hero], viewOf(hero, s), s.thresholds[hero], hero = true, height = h,
                            modifier = Modifier.fillMaxWidth().height(h),
                        )
                    }
                    for (keys in lay.small.chunked(lay.columns)) {
                        Row(
                            Modifier.fillMaxWidth().height(row).padding(top = ROW_GAP),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            for (key in keys) {
                                MetricCell(
                                    key, values[key], viewOf(key, s), s.thresholds[key], hero = false, height = row - ROW_GAP,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                            repeat(lay.columns - keys.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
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
                    style = brickNumber(plus, PLUS_MAX, p.textSecondary, FontWeight.SemiBold),
                    maxSize = PLUS_MAX, minSize = 18f, modifier = Modifier,
                )
            }
        }
    }
}

/**
 * One metric in a cell [height] tall: its label with the value right under it (sized to the cell's
 * height, capped, shrunk only when the width needs it), with a bar under it or a ring beside it.
 */
@Composable
@Suppress("LongParameterList")
private fun MetricCell(
    key: String,
    v: MetricValue?,
    view: String,
    thresholds: Thresholds?,
    hero: Boolean,
    height: Dp,
    modifier: Modifier,
) {
    val p = SkinState.palette
    val def = Metrics.byKey(key)
    val level = thresholdLevel(thresholds, v)
    val alert = when (level) {
        Level.ALARM -> p.socRed
        Level.WARN -> p.socYellow
        Level.OK -> null
    }
    val gaugeColor = alert ?: p.accentGreen
    val text = metricText(key, v)
    val sample = def?.let(::widestSample)
    val fitTo = widerMask(text, sample?.let { metricText(key, it) })
    val labelMax = if (hero) HERO_LABEL else SMALL_LABEL
    // The label's line at its largest: the value's room does not depend on how far the label shrank.
    val labelH = (labelMax * K * LINE_FACTOR).dp
    val barH = if (hero) 8.dp else 5.dp
    val bar = view == VIEW_BAR && def != null
    val valueH = (height - labelH).coerceAtLeast(0.dp)
    val textH = if (bar) (valueH - barH - 6.dp).coerceAtLeast(0.dp) else valueH
    val valueColor = alert ?: p.textPrimary
    Column(modifier) {
        FitText(
            text = stringResource(metricLabelRes(key)),
            style = brickText(p.textMuted, FontWeight.Medium),
            maxSize = labelMax, minSize = 18f, modifier = Modifier.fillMaxWidth(),
        )
        if (view == VIEW_RING && def != null) {
            Row(Modifier.fillMaxWidth().height(valueH), verticalAlignment = Alignment.CenterVertically) {
                Ring(
                    fraction = (v as? MetricValue.Num)?.let { def.fraction(it.v) },
                    color = gaugeColor, track = p.cardBorder,
                    modifier = Modifier.fillMaxHeight().padding(vertical = 4.dp).aspectRatio(1f, true),
                )
                Spacer(Modifier.width(12.dp))
                ValueText(text, fitTo, valueColor, textH, hero, Modifier.weight(1f))
            }
        } else {
            ValueText(text, fitTo, valueColor, textH, hero, Modifier.fillMaxWidth())
            if (bar) {
                Spacer(Modifier.height(6.dp))
                Bar(def.span(v), gaugeColor, p.cardBorder, Modifier.fillMaxWidth().height(barH))
            }
        }
    }
}

/**
 * The value as large as [height] allows (capped), shrunk further to fit the width, never wrapped.
 * The size is fitted to [fitTo] (the widest the value gets), so it holds still as digits come and go.
 * The font is the skin's numeric one (brickNumber), the digits tabular.
 */
@Composable
@Suppress("LongParameterList")
private fun ValueText(text: String, fitTo: String?, color: Color, height: Dp, hero: Boolean, modifier: Modifier) {
    val cap = if (hero) HERO_MAX_SP else SMALL_MAX_SP
    val sp = (height.value / LINE_FACTOR).coerceIn(MIN_SP, cap)
    val max = sp / K
    val style = brickNumber(
        text, max, color,
        weight = if (hero) FontWeight.Bold else FontWeight.SemiBold,
        letterSpacing = if (hero) (-0.5).sp else 0.sp,
    )
    FitText(
        text = AnnotatedString(text), style = style, maxSize = max, minSize = minOf(max, MIN_SP / K),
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

/** Largest label sizes (mockup px) of the hero and of a small cell. */
private const val HERO_LABEL = 26f
private const val SMALL_LABEL = 22f

/** Largest size (mockup px) of the «+N» tag. */
private const val PLUS_MAX = 24f
private val ROW_GAP = 6.dp
private const val HERO_MAX_SP = 72f
private const val SMALL_MAX_SP = 30f
private const val MIN_SP = 12f
private const val DEFAULT_DIGITS = 3
private const val RING_START = 135f
private const val RING_SWEEP = 270f
