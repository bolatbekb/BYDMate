@file:Suppress("TooManyFunctions") // the dial and its small pure geometry helpers

package com.bydmate.app.ui.home.bricks

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.app.ui.home.bricks.art.LocalBrickArt
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.STANDARD_DESIGN
import com.bydmate.bricks.DIAL_ARC
import com.bydmate.bricks.DIAL_GAUGE
import com.bydmate.bricks.DIAL_NEON
import com.bydmate.bricks.DIAL_MINIMAL
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Tacho
import com.bydmate.bricks.TachoScale
import com.bydmate.bricks.Thresholds
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin

/** Where the needle points for [fraction] of the scale (degrees, 0 = 3 o'clock, clockwise). */
internal fun needleAngleDeg(fraction: Float): Float = Tacho.START_DEG + fraction * Tacho.SWEEP_DEG

/** A major tick's label: the value divided by the scale's label divisor, as an integer. */
internal fun tickLabel(value: Double, s: TachoScale): String = (value / s.labelDiv).roundToLong().toString()

/** One tick of a dial: a major one carries a label. */
internal data class DialTick(val value: Double, val major: Boolean)

/** The major ticks of [s] and a minor one half way between each two. */
internal fun dialTicks(s: TachoScale): List<DialTick> {
    val majors = Tacho.majorTicks(s)
    return majors.flatMapIndexed { i, v ->
        val next = majors.getOrNull(i + 1)
        listOfNotNull(DialTick(v, true), next?.let { DialTick((v + it) / 2, false) })
    }
}

/** The tick labels' font size as a share of the dial's radius: smaller when a label has three digits. */
internal fun labelShare(s: TachoScale): Float {
    val longest = Tacho.majorTicks(s).maxOf { tickLabel(it, s).length }
    return if (longest >= LONG_LABEL) LABEL_SHARE_LONG else LABEL_SHARE
}

/** The other metrics' cells beside or under the dial: [columns] × [rows], the first [shown] of them. */
internal data class RestGrid(val columns: Int, val rows: Int, val shown: Int)

/**
 * As many of [count] cells as fit [wDp] × [hDp] (each at least [minCell] tall and 96 dp wide), in order;
 * [rowsFirst] fills a column down before opening the next one (the strip beside the dial). [maxRows] caps
 * the rows; [forceCols] pins the column count (1 = a single vertical stack) instead of filling the width.
 */
@Suppress("LongParameterList") // the pure grid fit: the cells, the box, the fill order and the per-size caps
internal fun restGrid(
    count: Int,
    wDp: Float,
    hDp: Float,
    rowsFirst: Boolean,
    minCell: Float = MIN_CELL_DP,
    maxRows: Int = Int.MAX_VALUE,
    forceCols: Int? = null,
): RestGrid {
    val rowsFit = floor((hDp + CELL_GAP_DP) / (minCell + CELL_GAP_DP)).toInt().coerceAtMost(maxRows)
    if (count <= 0 || rowsFit <= 0 || wDp < MIN_COL_DP) return RestGrid(0, 0, 0)
    val colsFit = forceCols ?: columnsFor(wDp, count)
    val columns: Int
    val rows: Int
    if (rowsFirst) {
        columns = min(colsFit, ceilDiv(count, rowsFit))
        rows = min(rowsFit, ceilDiv(count, columns))
    } else {
        columns = min(colsFit, count)
        rows = min(rowsFit, ceilDiv(count, columns))
    }
    return RestGrid(columns, rows, min(count, columns * rows))
}

private fun ceilDiv(a: Int, b: Int): Int = ceil(a / b.toFloat()).toInt()

/** A dial brick's body: the dial's [side], whether the cells sit [beside] it (else under it), and their [grid]. */
internal data class TachoLayout(val side: Float, val beside: Boolean, val grid: RestGrid)

/** How a dial brick shapes its rest cells at a given size: the dial's share, the row cap, a pinned column count. */
private data class TachoTuning(val dialShare: Float, val maxRows: Int, val forceCols: Int?)

/**
 * The per-size shaping of the rest cells (owner): a wide-and-short 4×2 stacks at most two readings in a
 * single column beside the dial; a square 3×3 shrinks the dial so that column still fits (it did not at the
 * 0.6 share — the strip fell below the 96 dp minimum and nothing drew); a 4×3 gives up to four rows; the
 * larger boxes keep the free grid that fills the room.
 */
private fun tachoTuning(size: BrickSize): TachoTuning = when {
    size.h == 2 && size.w >= 4 -> TachoTuning(dialShare = DIAL_SHARE, maxRows = 2, forceCols = 1)
    size.h == 3 && size.w <= 3 -> TachoTuning(dialShare = DIAL_SHARE_SQUARE, maxRows = 4, forceCols = 1)
    size.h == 3 -> TachoTuning(dialShare = DIAL_SHARE, maxRows = 4, forceCols = 1)
    else -> TachoTuning(dialShare = DIAL_SHARE, maxRows = Int.MAX_VALUE, forceCols = null)
}

/**
 * The dial and [others] cells in a body [wDp] × [hDp] at [size]: a wide body puts the dial at the left, a
 * tall one at the top, each taking at most the size's share of the long side; with no other metric, or no
 * room for one cell, the dial takes the whole body.
 */
internal fun tachoLayout(others: Int, size: BrickSize, wDp: Float, hDp: Float): TachoLayout {
    val whole = TachoLayout(min(wDp, hDp), beside = false, grid = RestGrid(0, 0, 0))
    if (others <= 0) return whole
    val t = tachoTuning(size)
    val beside = wDp >= hDp
    val side = if (beside) min(hDp, wDp * t.dialShare) else min(wDp, hDp * t.dialShare)
    val grid = if (beside) {
        restGrid(others, wDp - side - DIAL_GAP_DP, hDp, rowsFirst = true, maxRows = t.maxRows, forceCols = t.forceCols)
    } else {
        restGrid(others, wDp, hDp - side - DIAL_GAP_DP, rowsFirst = false, maxRows = t.maxRows, forceCols = t.forceCols)
    }
    return if (grid.shown == 0) whole else TachoLayout(side, beside, grid)
}

/**
 * A round dial for [key] on [scale] in one of five [design]s (ruling: owner wants several modern faces):
 *  • «standard» — the classic 240° ticked face with labels, the red zone and a thin needle;
 *  • «dialMinimal» — a thin track with a bright progress arc and a tip knob, no ticks;
 *  • «dialArc» — a thick rounded gauge arc that fills with the value, no needle;
 *  • «dialGauge» — the ticked face over a green→amber→red graduated ring, with the needle;
 *  • «dialNeon» — a dark track with a glowing progress arc on a dark skin.
 * The value sits in the middle with the unit under it («×1000» small in the bottom gap when the labels are
 * thousands); every size follows the dial's side; the moving part alone animates; the number takes
 * [thresholds]' tone.
 */
@Composable
internal fun Tachometer(
    key: String,
    v: MetricValue?,
    scale: TachoScale,
    modifier: Modifier,
    thresholds: Thresholds? = null,
    design: String = STANDARD_DESIGN,
) {
    val num = (v as? MetricValue.Num)?.v
    // the tile's own dial wins; the standard one is the look's (the set may draw another)
    val dial = if (design == STANDARD_DESIGN) LocalBrickArt.current.dial ?: design else design
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = min(maxWidth.value, maxHeight.value)
        Box(Modifier.size(side.dp)) {
            DialBack(dial, scale, Modifier.fillMaxSize())
            DialMotion(dial, Tacho.fraction(scale, num), Modifier.fillMaxSize())
            DialCentre(key, v, scale, thresholds, side / 2f)
        }
    }
}

/** The dial's static backdrop (drawn again only on a new size or skin): the ticked face or a plain track by [design]. */
@Composable
private fun DialBack(design: String, scale: TachoScale, modifier: Modifier) {
    when (design) {
        DIAL_MINIMAL -> TrackArc(scale, modifier, MIN_TRACK_W, ARC_AT)
        DIAL_ARC -> TrackArc(scale, modifier, ARC_TRACK_W, ARC_AT_THICK)
        DIAL_NEON -> TrackArc(scale, modifier, NEON_CORE_W, ARC_AT, dim = true)
        else -> DialFace(scale, modifier, gradient = design == DIAL_GAUGE)
    }
}

/** The dial's moving part on its own layer, animated: the needle or a progress arc by [design]. */
@Composable
private fun DialMotion(design: String, fraction: Float, modifier: Modifier) {
    val accent = SkinState.palette.accentGreen
    val f = animateFloatAsState(fraction, tween(NEEDLE_MS), label = "dial").value
    Canvas(modifier.graphicsLayer()) {
        val r = size.minDimension / 2f
        val sweep = f * Tacho.SWEEP_DEG
        when (design) {
            DIAL_ARC -> {
                if (sweep > 0f) drawArcAt(accent, Tacho.START_DEG, sweep, r * ARC_AT_THICK, r * ARC_TRACK_W)
            }
            DIAL_MINIMAL -> {
                if (sweep > 0f) drawArcAt(accent, Tacho.START_DEG, sweep, r * ARC_AT, r * MIN_TRACK_W)
                drawCircle(accent, r * MIN_KNOB, polar(needleAngleDeg(f), r * ARC_AT))
            }
            DIAL_NEON -> {
                for ((w, a) in NEON_LAYERS) if (sweep > 0f) {
                    drawArcAt(accent.copy(alpha = a), Tacho.START_DEG, sweep, r * ARC_AT, r * w)
                }
                drawCircle(accent, r * MIN_KNOB, polar(needleAngleDeg(f), r * ARC_AT))
            }
            else -> {
                val a = needleAngleDeg(f)
                drawLine(accent, polar(a, r * NEEDLE_IN), polar(a, r * NEEDLE_OUT), r * NEEDLE_W, StrokeCap.Round)
            }
        }
    }
}

/** A plain track arc for the needle-less faces: the muted (or [dim] card) ring, the red zone drawn over it. */
@Composable
private fun TrackArc(scale: TachoScale, modifier: Modifier, width: Float, at: Float, dim: Boolean = false) {
    val p = SkinState.palette
    val track = if (dim) p.cardBorder else p.textMuted.copy(alpha = TRACK_ALPHA)
    val red = p.socRed.copy(alpha = RED_TRACK_ALPHA)
    Box(
        modifier.drawWithCache {
            val r = size.minDimension / 2f
            onDrawBehind {
                drawArcAt(track, Tacho.START_DEG, Tacho.SWEEP_DEG, r * at, r * width)
                scale.redFrom?.let { from ->
                    val f = Tacho.fraction(scale, from)
                    drawArcAt(red, needleAngleDeg(f), (1f - f) * Tacho.SWEEP_DEG, r * at, r * width)
                }
            }
        },
    )
}

/**
 * The ticked face: the base ring (muted, or a green→amber→red [gradient] for the gauge design), the red
 * zone (not with the gradient — it already reds at the top), the major and minor ticks and their labels.
 */
@Composable
private fun DialFace(scale: TachoScale, modifier: Modifier, gradient: Boolean = false) {
    val p = SkinState.palette
    val measurer = rememberTextMeasurer()
    val labelStyle = brickNumber("0", LABEL_PROBE, p.textSecondary, hero = false)
    val muted = p.textMuted
    val red = p.socRed
    val accent = p.accentGreen
    Box(
        modifier.drawWithCache {
            val r = size.minDimension / 2f
            val ts = labelStyle.copy(fontSize = (r * labelShare(scale) / density / fontScale).sp)
            val ticks = dialTicks(scale)
            val labels = ticks.filter { it.major }.map { it to measurer.measure(tickLabel(it.value, scale), ts) }
            onDrawBehind {
                if (gradient) {
                    drawGaugeRing(accent, red, r * ARC_AT, r * GAUGE_W)
                } else {
                    drawArcAt(muted, Tacho.START_DEG, Tacho.SWEEP_DEG, r * ARC_AT, r * ARC_W)
                    scale.redFrom?.let { from ->
                        val f = Tacho.fraction(scale, from)
                        drawArcAt(red, needleAngleDeg(f), (1f - f) * Tacho.SWEEP_DEG, r * ARC_AT, r * RED_W)
                    }
                }
                for (t in ticks) {
                    val a = needleAngleDeg(Tacho.fraction(scale, t.value))
                    val inner = if (t.major) MAJOR_IN else MINOR_IN
                    drawLine(muted, polar(a, r * inner), polar(a, r * TICK_OUT), r * (if (t.major) MAJOR_W else MINOR_W))
                }
                for ((t, m) in labels) {
                    val at = polar(needleAngleDeg(Tacho.fraction(scale, t.value)), r * LABEL_AT)
                    drawText(m, topLeft = Offset(at.x - m.size.width / 2f, at.y - m.size.height / 2f))
                }
            }
        },
    )
}

/** The gauge design's base ring: short arc segments ramped [green] → amber → [red] across the sweep. */
private fun DrawScope.drawGaugeRing(green: Color, red: Color, radius: Float, width: Float) {
    val step = Tacho.SWEEP_DEG / GAUGE_SEGMENTS
    for (i in 0 until GAUGE_SEGMENTS) {
        val t = i / (GAUGE_SEGMENTS - 1f)
        val c = if (t < GAUGE_MID) lerp(green, GAUGE_AMBER, t / GAUGE_MID)
        else lerp(GAUGE_AMBER, red, (t - GAUGE_MID) / (1f - GAUGE_MID))
        drawArcAt(c, Tacho.START_DEG + i * step, step + GAUGE_OVERLAP, radius, width)
    }
}

/**
 * The value (its number) and the unit under it, sized by the dial's radius [rDp]; «×1000» small in the
 * arc's bottom gap, apart from them, so it labels the scale and does not read as a multiplier on the number.
 */
@Composable
private fun DialCentre(key: String, v: MetricValue?, scale: TachoScale, thresholds: Thresholds?, rDp: Float) {
    val p = SkinState.palette
    val numberText = rememberNumberText(key)
    val number = splitValue(metricText(key, v)).first
    val unit = splitValue(numberText(scale.min)).second.trim()
    val widest = splitValue(numberText(scale.max)).first
    val color = metricColor(key, thresholds, v, BricksHomeSettings.colorful) ?: p.textPrimary
    val numberSp = rDp * NUMBER_H / LINE
    CentreLine(rDp, NUMBER_TOP, NUMBER_H) {
        FitText(
            text = AnnotatedString(number),
            style = brickNumber(number, numberSp / K, color, hero = true),
            maxSize = numberSp / K, minSize = MIN_TEXT_SP / K, modifier = Modifier,
            fitTo = widerMask(number, widest)?.let(::AnnotatedString),
        )
    }
    if (unit.isNotEmpty()) CentreWord(unit, rDp, UNIT_TOP, UNIT_H, brickText(p.textMuted, FontWeight.Medium))
    if (scale.labelDiv == THOUSAND) {
        CentreWord(TIMES_THOUSAND, rDp, MULT_TOP, MULT_H, brickText(p.textSecondary, FontWeight.Medium), MULT_W)
    }
}

@Composable
@Suppress("LongParameterList")
private fun CentreWord(
    text: String,
    rDp: Float,
    top: Float,
    height: Float,
    style: TextStyle,
    width: Float = CENTRE_W,
) {
    val sp = rDp * height / LINE
    CentreLine(rDp, top, height, width) {
        FitText(text = text, style = style, maxSize = sp / K, minSize = MIN_TEXT_SP / K, modifier = Modifier)
    }
}

/** A line [width] wide, [height] tall (shares of the radius [rDp]), its top [top] from the centre, centred across. */
@Composable
private fun CentreLine(
    rDp: Float,
    top: Float,
    height: Float,
    width: Float = CENTRE_W,
    content: @Composable () -> Unit,
) {
    val w: Dp = (rDp * width).dp
    Box(
        Modifier.offset(x = (rDp - rDp * width / 2f).dp, y = (rDp + rDp * top).dp).size(w, (rDp * height).dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private fun DrawScope.drawArcAt(color: Color, start: Float, sweep: Float, radius: Float, width: Float) {
    drawArc(
        color, start, sweep, useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius), size = Size(radius * 2, radius * 2),
        style = Stroke(width, cap = StrokeCap.Butt),
    )
}

/** The point at [deg] degrees (0 = 3 o'clock, clockwise) and [radius] from the centre. */
private fun DrawScope.polar(deg: Float, radius: Float): Offset {
    val rad = deg * PI / HALF_TURN
    return Offset(center.x + radius * cos(rad).toFloat(), center.y + radius * sin(rad).toFloat())
}

private const val HALF_TURN = 180.0
private const val THOUSAND = 1000
private const val TIMES_THOUSAND = "×1000"
private const val NEEDLE_MS = 250
private const val LINE = 1.25f
private const val MIN_TEXT_SP = 6f
private const val LABEL_PROBE = 24f

/** Layout of a dial brick's body (dp): the dial's most of the long side, the gaps, the least cell. */
private const val DIAL_SHARE = 0.6f
/** A square body (3×3) gives the dial less, so a column of readings keeps its 96 dp beside it. */
private const val DIAL_SHARE_SQUARE = 0.5f
/** The gap between the dial and its cells (dp). */
internal const val DIAL_GAP_DP = 12f
private const val CELL_GAP_DP = 6f
private const val MIN_CELL_DP = 56f
private const val MIN_COL_DP = 96f

/**
 * Shares of the dial's radius. Labels sit inside the ticks; the needle runs over the tick ring only,
 * clear of the labels (on the emulator a longer resting needle hid the «0»).
 */
private const val ARC_AT = 0.95f
private const val ARC_W = 0.025f
private const val RED_W = 0.06f
private const val TICK_OUT = 0.95f
private const val MAJOR_IN = 0.80f
private const val MINOR_IN = 0.87f
private const val MAJOR_W = 0.03f
private const val MINOR_W = 0.015f
private const val LABEL_AT = 0.66f
private const val LABEL_SHARE = 0.15f
private const val LABEL_SHARE_LONG = 0.12f
private const val LONG_LABEL = 3
private const val NEEDLE_IN = 0.76f
private const val NEEDLE_OUT = 0.96f
private const val NEEDLE_W = 0.05f

/** The other dial faces (shares of the radius / alphas). */
private const val TRACK_ALPHA = 0.35f
private const val RED_TRACK_ALPHA = 0.5f
private const val MIN_TRACK_W = 0.035f // «dialMinimal»: a thin track and progress arc
private const val MIN_KNOB = 0.05f // the round cap at the tip of the minimal / neon progress arc
private const val ARC_AT_THICK = 0.85f // «dialArc»: a thick gauge arc, drawn further in so its width fits
private const val ARC_TRACK_W = 0.14f
private const val NEON_CORE_W = 0.055f // «dialNeon»: the glowing core, with the softer wide layers over it
private val NEON_LAYERS = listOf(0.16f to 0.16f, 0.10f to 0.30f, NEON_CORE_W to 1f)
private const val GAUGE_W = 0.05f // «dialGauge»: the graduated base ring under the ticks
private const val GAUGE_SEGMENTS = 40
private const val GAUGE_MID = 0.6f // green → amber over the first 60 % of the sweep, amber → red over the rest
private const val GAUGE_OVERLAP = 0.6f // degrees of overlap between segments, so no seam shows
private val GAUGE_AMBER = Color(0xFFF2B45C)

/** The centre text: width, and each line's top (from the centre) and height, as shares of the radius. */
private const val CENTRE_W = 0.84f
private const val NUMBER_TOP = -0.22f
private const val NUMBER_H = 0.38f
private const val UNIT_TOP = 0.17f
private const val UNIT_H = 0.15f
/** «×1000» in the arc's bottom gap: below the arc ends (0.475), the end labels (≤ 0.41) and the resting
 * needle (≤ 0.51), clear of the needle at rest (x ≈ −0.83). */
private const val MULT_TOP = 0.58f
private const val MULT_H = 0.12f
private const val MULT_W = 0.5f
