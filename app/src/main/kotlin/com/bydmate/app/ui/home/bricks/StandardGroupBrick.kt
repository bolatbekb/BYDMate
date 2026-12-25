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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.app.ui.home.bricks.art.ArtIconImage
import com.bydmate.app.ui.home.bricks.art.LocalBrickArt
import com.bydmate.bricks.APPROX_MARK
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
import com.bydmate.bricks.VIEW_TACHO
import com.bydmate.bricks.Tacho
import com.bydmate.bricks.TachoScale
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
        MetricKind.STATE, MetricKind.MULTI -> null
    }
}

/** [s] with every digit as 0: with tabular digits, as wide as any number of its shape. */
internal fun digitMask(s: String): String = s.map { if (it.isDigit()) '0' else it }.joinToString("")

/** What to fit the size to: the wider (in characters) of [text] and [template], digits masked; null for a word. */
internal fun widerMask(text: String, template: String?): String? {
    if (template == null) return null
    // an estimate's «≈» (tank litres) widens the template too, else the number is fitted without it and cut off
    val sample = if (text.startsWith(APPROX_MARK) && !template.startsWith(APPROX_MARK)) APPROX_MARK + template else template
    val a = digitMask(sample)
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
    BrickCard { GroupBody(instance, spec, values) }
}

/** Everything [StandardGroupBrick] draws inside its card; the panels («Сегодня / период», «Здоровье») reuse it at 1×1..3×1. */
@Composable
internal fun GroupBody(instance: BrickInstance, spec: BrickTypeSpec, values: Map<String, MetricValue?>) {
    val isPhev = LocalBricksPhev.current
    val cellDiag = LocalBricksCellDiag.current
    val s = instance.settings
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val enabled = remember(s, spec, isPhev, cellDiag) { enabledKeys(s, spec, isPhev, cellDiag) }
    // A temperature sensor whose fid returned a sentinel (so its value is null) is hidden, not shown as «—».
    val shownKeys = enabled.filter { it == s.hero || it == s.hero2 || tempKindOf(it) == null || values[it] != null }
    // One ticker for every graph of the brick (strip and cells), only when the brick draws a graph.
    val tick = if (shownKeys.any { isGraphView(groupView(s, spec, it, size)) }) rememberGraphTick() else null
    val compact = size.shape == SizeShape.TINY || size.shape == SizeShape.ROW
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(horizontal = if (compact) 12.dp else 18.dp, vertical = if (compact) 8.dp else 14.dp),
    ) {
        val maxColumns = columnsFor(maxWidth.value, sizePlan(size, hasGraph = false).columns)
        val lay = remember(shownKeys, s, spec, size, maxColumns) {
            sizedLayout(shownKeys, s.hero, size, { groupView(s, spec, it, size) }, maxColumns, hero2 = s.hero2)
        }
        val dial = heroTacho(lay.hero, s, spec, size)
        val dial2 = dial?.let { heroTacho(lay.hero2, s, spec, size) }
        when {
            size.shape == SizeShape.TINY -> TinyGroup(instance.typeId, lay, values, s, maxHeight.value)
            size.shape == SizeShape.ROW ->
                RowGroup(lay, lay.graph?.let { groupView(s, spec, it, size) }, values, s, maxHeight.value, tick)
            dial != null && dial2 != null -> TwoDialGroup(
                instance.typeId, dial to dial2, shownKeys, values, s,
                GroupCtx(spec, size, tick, instance.designId), maxWidth.value, maxHeight.value,
            )
            dial != null -> TachoGroup(
                instance.typeId, dial, shownKeys, values, s,
                GroupCtx(spec, size, tick, instance.designId), maxWidth.value, maxHeight.value,
            )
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

/** The hero metric drawn as a dial: its key and scale. */
internal data class HeroDial(val key: String, val scale: TachoScale)

/** The hero's dial when its resolved view is a tacho (only on sizes past 3×1), else null. */
internal fun heroTacho(hero: String?, s: BrickSettings, spec: BrickTypeSpec, size: BrickSize): HeroDial? {
    if (hero == null || groupView(s, spec, hero, size) != VIEW_TACHO) return null
    return Tacho.scale(hero)?.let { HeroDial(hero, it) }
}

/** What every cell of a group needs from its brick: the type spec, the size, the graph ticker and the dial design. */
private data class GroupCtx(val spec: BrickTypeSpec, val size: BrickSize, val tick: State<Long>?, val design: String)

/**
 * A group whose hero is a dial: under the title, the dial in a square at the left (wide body) or the top
 * (tall body), the other metrics as small cells in the rest, as many as fit, in order (the others count in
 * «+N»); with none of them, or no room, the dial takes the whole body.
 */
@Composable
@Suppress("LongParameterList")
private fun TachoGroup(
    typeId: String,
    dial: HeroDial,
    enabled: List<String>,
    values: Map<String, MetricValue?>,
    s: BrickSettings,
    ctx: GroupCtx,
    wDp: Float,
    hDp: Float,
) {
    val rest = enabled.filter { it != dial.key && it != s.hero2 }
    val plan = tachoLayout(rest.size, ctx.size, wDp, hDp - HEADER_DP)
    val shown = rest.take(plan.grid.shown)
    val gauge: @Composable (Modifier) -> Unit = { m ->
        Tachometer(dial.key, values[dial.key], dial.scale, m, s.thresholds[dial.key], ctx.design)
    }
    Column(Modifier.fillMaxSize()) {
        BrickHeader(s.title ?: stringResource(brickTitleRes(typeId)), rest.size - shown.size)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                shown.isEmpty() -> gauge(Modifier.fillMaxSize())
                plan.beside -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    gauge(Modifier.fillMaxHeight().width(plan.side.dp))
                    Spacer(Modifier.width(DIAL_GAP_DP.dp))
                    RestCells(shown, plan.grid.columns, values, s, ctx, Modifier.weight(1f).fillMaxHeight())
                }
                else -> Column(Modifier.fillMaxSize()) {
                    gauge(Modifier.fillMaxWidth().height(plan.side.dp))
                    Spacer(Modifier.height(DIAL_GAP_DP.dp))
                    RestCells(shown, plan.grid.columns, values, s, ctx, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}

/**
 * Two main metrics, both dials (the two motors' revs): the pair side by side, and the other metrics in the rest —
 * to the right when the body is wide enough for a column of cells, else under the pair; with none of them the pair
 * takes the whole body.
 */
@Composable
@Suppress("LongParameterList")
private fun TwoDialGroup(
    typeId: String,
    dials: Pair<HeroDial, HeroDial>,
    enabled: List<String>,
    values: Map<String, MetricValue?>,
    s: BrickSettings,
    ctx: GroupCtx,
    wDp: Float,
    hDp: Float,
) {
    val (a, b) = dials
    val rest = enabled.filter { it != a.key && it != b.key }
    val bodyH = hDp - HEADER_DP - 6f
    val beside = wDp - 2 * bodyH - DIAL_GAP_DP >= MIN_CELLS_W
    val side = when {
        rest.isEmpty() -> minOf((wDp - DIAL_GAP_DP) / 2, bodyH)
        beside -> minOf(bodyH, (wDp * PAIR_SHARE - DIAL_GAP_DP) / 2)
        else -> minOf((wDp - DIAL_GAP_DP) / 2, bodyH * PAIR_SHARE)
    }.coerceAtLeast(0f)
    val columns = if (beside) 1 else (wDp / MIN_CELLS_W).toInt().coerceIn(1, MAX_PAIR_COLUMNS)
    val rows = if (beside) {
        ((bodyH + ROW_GAP.value) / (MAX_DIAL_CELL / 2 + ROW_GAP.value)).toInt().coerceAtLeast(1)
    } else {
        ((bodyH - side - DIAL_GAP_DP + ROW_GAP.value) / (MAX_DIAL_CELL / 2 + ROW_GAP.value)).toInt().coerceAtLeast(0)
    }
    val shown = rest.take(columns * rows)
    val pair: @Composable (Modifier) -> Unit = { m ->
        Row(m, horizontalArrangement = Arrangement.spacedBy(DIAL_GAP_DP.dp, Alignment.CenterHorizontally)) {
            for (d in listOf(a, b)) {
                Tachometer(d.key, values[d.key], d.scale, Modifier.size(side.dp), s.thresholds[d.key], ctx.design)
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        BrickHeader(s.title ?: stringResource(brickTitleRes(typeId)), rest.size - shown.size)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                shown.isEmpty() -> pair(Modifier.fillMaxWidth())
                beside -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    pair(Modifier.width((2 * side + DIAL_GAP_DP).dp))
                    Spacer(Modifier.width(DIAL_GAP_DP.dp))
                    RestCells(shown, columns, values, s, ctx, Modifier.weight(1f).fillMaxHeight())
                }
                else -> Column(Modifier.fillMaxSize()) {
                    pair(Modifier.fillMaxWidth().height(side.dp))
                    Spacer(Modifier.height(DIAL_GAP_DP.dp))
                    RestCells(shown, columns, values, s, ctx, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}

/** The small cells beside or under a dial: [columns] across, the rows centred, each at most [MAX_DIAL_CELL] tall. */
@Composable
@Suppress("LongParameterList")
private fun RestCells(
    keys: List<String>,
    columns: Int,
    values: Map<String, MetricValue?>,
    s: BrickSettings,
    ctx: GroupCtx,
    modifier: Modifier,
) {
    val rows = keys.chunked(columns.coerceAtLeast(1))
    BoxWithConstraints(modifier) {
        val cellH = ((maxHeight.value + ROW_GAP.value) / rows.size - ROW_GAP.value).coerceIn(0f, MAX_DIAL_CELL)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(ROW_GAP, Alignment.CenterVertically)) {
            for (row in rows) {
                Row(Modifier.fillMaxWidth().height(cellH.dp), horizontalArrangement = Arrangement.spacedBy(COL_GAP)) {
                    for (key in row) {
                        MetricCell(
                            key, values[key], groupView(s, ctx.spec, key, ctx.size), s.thresholds[key], hero = false,
                            heightDp = cellH, tick = ctx.tick, modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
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
    val valueDp = totalDp * (1f - TINY_ICON_SHARE)
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        ArtIconImage(
            brickIcon(typeId, null), tint = p.accentGreen,
            modifier = Modifier.fillMaxWidth().weight(TINY_ICON_SHARE).padding(bottom = 2.dp),
        )
        Box(Modifier.fillMaxWidth().weight(1f - TINY_ICON_SHARE), contentAlignment = Alignment.Center) {
            RowValue(hero, values, s, lineFonts(valueDp), Modifier)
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
        } else if (lay.small.size > 1) {
            // a wide row (6×1): each small value with its own caption
            for (key in lay.small) {
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(ROW_VALUE_WEIGHT), verticalArrangement = Arrangement.Center) {
                    FitText(
                        text = stringResource(metricLabelRes(key)),
                        style = brickText(p.textMuted, FontWeight.Medium),
                        maxSize = f.labelSp * SMALL_RATIO / K, minSize = MIN_LINE_LABEL / K, modifier = Modifier.fillMaxWidth(),
                    )
                    RowValue(key, values, s, lineFonts(totalDp * SMALL_RATIO), Modifier.fillMaxWidth())
                }
            }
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
    val tone = key?.let { metricColor(it, s.thresholds[it], v, BricksHomeSettings.colorful) }
    ValueText(text, fitTo, tone ?: p.textPrimary, f, hero = true, modifier)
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
        val hero2 = lay.hero2
        if (hero != null && hero2 != null) {
            Row(Modifier.fillMaxWidth().height(split.hero.dp), horizontalArrangement = Arrangement.spacedBy(COL_GAP)) {
                for (key in listOf(hero, hero2)) {
                    MetricCell(
                        key, values[key], groupView(s, spec, key, size), s.thresholds[key], hero = true,
                        heightDp = split.hero, tick = tick, modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        } else if (hero != null) {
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
internal fun BrickHeader(title: String, hidden: Int) {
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
internal fun alertColor(thresholds: Thresholds?, v: MetricValue?): Color? {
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
internal fun MetricCell(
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
    val valueColor = metricColor(key, thresholds, v, BricksHomeSettings.colorful) ?: p.textPrimary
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
            graph -> {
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
    val valueColor = metricColor(key, thresholds, v, BricksHomeSettings.colorful) ?: p.textPrimary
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
                    style = brickNumber(text, valueSp / K, valueColor, hero = false),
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

/** A bar draws a fill only for a span with a visible width. */
internal fun barVisible(span: Pair<Float, Float>?): Boolean = span != null && span.second - span.first > 0.001f

@Composable
internal fun Bar(span: Pair<Float, Float>?, color: Color, track: Color, modifier: Modifier) {
    val style = LocalBrickArt.current.bar
    Canvas(modifier) {
        val r = if (style.rounded) CornerRadius(size.height / 2f) else CornerRadius.Zero
        if (style.segments > 0) {
            drawBarSegments(style.segments, span, color, track, r)
            return@Canvas
        }
        drawRoundRect(track, cornerRadius = r)
        if (!barVisible(span)) return@Canvas
        val (a, b) = span ?: return@Canvas
        val from = minOf(a, b) * size.width
        val to = maxOf(a, b) * size.width
        val w = maxOf(to - from, size.height)
        drawRoundRect(color, topLeft = Offset(from.coerceAtMost(size.width - w), 0f), size = Size(w, size.height), cornerRadius = r)
    }
}

/** A segmented bar: [count] cells, lit where the span covers their middle. */
private fun DrawScope.drawBarSegments(count: Int, span: Pair<Float, Float>?, color: Color, track: Color, r: CornerRadius) {
    val gap = size.height * SEGMENT_GAP_SHARE
    val cell = (size.width - gap * (count - 1)) / count
    val lo = span?.let { minOf(it.first, it.second) }
    val hi = span?.let { maxOf(it.first, it.second) }
    for (i in 0 until count) {
        val mid = (i + 0.5f) / count
        val lit = barVisible(span) && lo != null && hi != null && mid in lo..hi
        drawRoundRect(if (lit) color else track, topLeft = Offset(i * (cell + gap), 0f), size = Size(cell, size.height), cornerRadius = r)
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
    val style = LocalBrickArt.current.ring
    Canvas(modifier) {
        val stroke = size.minDimension * style.strokeShare
        val inset = stroke / 2f
        val box = Size(size.width - stroke, size.height - stroke)
        val tl = Offset(inset, inset)
        val cap = if (style.roundCaps) StrokeCap.Round else StrokeCap.Butt
        if (style.segments > 0) {
            // [segments] arcs with a small gap, lit up to the fraction
            val step = sweep / style.segments
            val lit = ((fraction ?: 0f) * style.segments + 0.5f).toInt()
            for (i in 0 until style.segments) {
                drawArc(
                    if (i < lit) color else track, start + i * step, step * (1f - SEGMENT_GAP_SHARE), false, tl, box,
                    style = Stroke(stroke, cap = cap),
                )
            }
            return@Canvas
        }
        drawArc(track, start, sweep, false, tl, box, style = Stroke(stroke, cap = cap))
        if (fraction != null && fraction > 0f) {
            drawArc(color, start, sweep * fraction, false, tl, box, style = Stroke(stroke, cap = cap))
        }
    }
}

/** The gap between the segments of a segmented ring or bar, as a share of a segment (ring) or of the height (bar). */
private const val SEGMENT_GAP_SHARE = 0.25f

/** A line of text is about this much taller than its font size. */
private const val LINE_FACTOR = 1.25f

/** Largest size (mockup px) of the «+N» tag. */
private const val PLUS_MAX = 24f
private val ROW_GAP = 6.dp

/** A dial group's title line and the gap under it (dp), and its tallest small cell. */
private const val HEADER_DP = 26f
private const val MAX_DIAL_CELL = 96f

// two dials: the pair's share of the long side, the narrowest column of cells beside it, the columns under it
private const val PAIR_SHARE = 0.62f
private const val MIN_CELLS_W = 150f
private const val MAX_PAIR_COLUMNS = 3
private val COL_GAP = 16.dp

/** Share of the graph strip's height its label-and-value line takes, and the line's largest value (sp). */
private const val STRIP_LINE_SHARE = 0.34f
private const val STRIP_VALUE_MAX = 30f
private const val DEFAULT_DIGITS = 3

/** One-line sizes: each value's share of the width (the label takes [ROW_LABEL_WEIGHT]), the small value's line share. */
private const val ROW_VALUE_WEIGHT = 1f
private const val SMALL_RATIO = 0.7f
private const val RING_START = 135f
private const val RING_SWEEP = 270f
