package com.bydmate.app.ui.home.bricks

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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.app.ui.home.bricks.art.ArtIconImage
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.profile
import com.bydmate.bricks.MetricDef
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.VIEW_BAR
import com.bydmate.bricks.VIEW_GAUGE
import com.bydmate.bricks.VIEW_GRAPH15
import com.bydmate.bricks.VIEW_GRAPH5
import com.bydmate.bricks.VIEW_GRAPH60
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.VIEW_RING
import com.bydmate.bricks.graphMinutes
import com.bydmate.bricks.singleView
import com.bydmate.bricks.shape
import com.bydmate.bricks.sizeOf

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
    val cellDiag = LocalBricksCellDiag.current
    val def = key?.let(Metrics::byKey)?.takeIf { Metrics.available(it, isPhev, cellDiag) }
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val label = s.title ?: stringResource(if (def != null) metricLabelRes(def.key) else R.string.bricks_title_single)
    BrickCard {
        when (size.shape) {
            SizeShape.TINY -> Column(
                Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ArtIconImage(
                    brickIcon(instance.typeId, def), tint = p.accentGreen,
                    modifier = Modifier.fillMaxWidth().weight(TINY_ICON_SHARE).padding(bottom = 2.dp),
                )
                Box(Modifier.fillMaxWidth().weight(1f - TINY_ICON_SHARE), contentAlignment = Alignment.Center) {
                    if (key == null || def == null) {
                        BigValue(DASH, null, p.textMuted, Modifier.fillMaxSize(), center = true)
                    } else {
                        SingleView(key, def, values[key], singleView(s, def, size), instance, size, center = true)
                    }
                }
            }
            SizeShape.ROW -> Row(
                Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FitText(
                    text = label,
                    style = brickText(p.textMuted, FontWeight.Medium, 0.3.sp),
                    maxSize = 26f, minSize = 14f, modifier = Modifier.weight(ROW_LABEL_WEIGHT),
                )
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(if (size.profile.singleWideValue) 2f else 1f).fillMaxHeight()) {
                    if (key == null || def == null) {
                        BigValue(DASH, null, p.textMuted, Modifier.fillMaxSize())
                    } else {
                        SingleView(key, def, values[key], singleView(s, def, size), instance, size)
                    }
                }
            }
            else -> Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    if (key == null || def == null) {
                        BigValue(DASH, null, p.textMuted, Modifier.fillMaxSize())
                    } else {
                        SingleView(key, def, values[key], singleView(s, def, size), instance, size)
                    }
                }
                Spacer(Modifier.height(4.dp))
                FitText(
                    text = label,
                    style = brickText(p.textMuted, FontWeight.Medium, 0.3.sp),
                    maxSize = 26f, minSize = 18f, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun SingleView(
    key: String,
    def: MetricDef,
    v: MetricValue?,
    view: String,
    instance: BrickInstance,
    size: BrickSize,
    center: Boolean = false,
) {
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
    val valueColor = metricColor(key, instance.settings.thresholds[key], v, BricksHomeSettings.colorful) ?: p.textPrimary
    val gaugeColor = alert ?: p.accentGreen
    val num = (v as? MetricValue.Num)?.v
    when (view) {
        VIEW_GRAPH5, VIEW_GRAPH15, VIEW_GRAPH60 -> if (size.shape == SizeShape.ROW) {
            InlineGraph(key, graphMinutes(view), text, fitTo, valueColor, alert)
        } else {
            Graph(
                key, graphMinutes(view), text, fitTo, valueColor, alert,
                showRange = size.profile.singleShowRange,
            )
        }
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
        else -> BigValue(text, fitTo, valueColor, Modifier.fillMaxSize(), center = center)
    }
}

/** 3×1: the value and, beside it, the last [minutes] of [key] as a line (nothing while fewer than two values). */
@Composable
@Suppress("LongParameterList")
private fun InlineGraph(key: String, minutes: Int, text: String, fitTo: String?, valueColor: Color, alert: Color?) {
    val p = SkinState.palette
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        BigValue(text, fitTo, valueColor, Modifier.weight(1f).fillMaxHeight())
        Spacer(Modifier.width(10.dp))
        Sparkline(
            key, minutes, p.accentGreen, alert ?: p.accentGreen, p.cardBorder,
            Modifier.weight(1f).fillMaxHeight().padding(vertical = 4.dp),
        )
    }
}

/**
 * The last [minutes] of [key] from [BrickHistory], redrawn once a second while the screen is started:
 * the current value on top, the line under it; fewer than two values say «Копим данные…». [showRange]
 * writes the window's min/max at the line's right edge (the large graph of an L brick).
 */
@Composable
@Suppress("LongParameterList")
private fun Graph(
    key: String,
    minutes: Int,
    text: String,
    fitTo: String?,
    valueColor: Color,
    alert: Color?,
    showRange: Boolean,
) {
    val p = SkinState.palette
    // One ticker for the graph: the yes/no below and the line share it.
    val tick = rememberGraphTick()
    // Only the yes/no is read in composition: it recomposes when it flips, not every second.
    val enough by rememberEnoughPoints(key, minutes, tick)
    Column(Modifier.fillMaxSize()) {
        BigValue(text, fitTo, valueColor, Modifier.fillMaxWidth().weight(VALUE_WEIGHT))
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().weight(1f - VALUE_WEIGHT), contentAlignment = Alignment.Center) {
            if (!enough) {
                FitText(
                    text = stringResource(R.string.bricks_collecting),
                    style = brickText(p.textMuted, FontWeight.Medium),
                    maxSize = 24f, minSize = 18f, modifier = Modifier,
                )
            } else {
                Sparkline(
                    key, minutes, p.accentGreen, alert ?: p.accentGreen, p.cardBorder, Modifier.fillMaxSize(),
                    showRange = showRange, rangeColor = p.textMuted, tick = tick,
                )
            }
        }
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
        val style = brickNumber(number, max, color, hero = true, letterSpacing = (-0.5).sp)
        Row(verticalAlignment = Alignment.Bottom) {
            FitText(
                text = AnnotatedString(number), style = style, maxSize = max, minSize = minOf(max, MIN_SP / K),
                modifier = Modifier.weight(1f, fill = false), fitTo = fitTo?.let(::AnnotatedString),
            )
            if (unit.isNotEmpty()) {
                val u = max * UNIT_RATIO
                FitText(
                    text = unit,
                    style = brickText(color.copy(alpha = 0.75f), FontWeight.SemiBold),
                    maxSize = u, minSize = minOf(u, MIN_SP / K),
                    modifier = Modifier.padding(bottom = unitPad),
                )
            }
        }
    }
}

/** The font size (FitText units) for a line [height] tall. */
private fun sizeFor(height: Dp): Float = (height.value / LINE_FACTOR).coerceIn(MIN_SP, MAX_SP) / K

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
