@file:Suppress("TooManyFunctions") // the car outline and its small drawing helpers

package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.graphite.FitText
import com.bydmate.app.ui.tech.TechPanelVisuals
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.SeatState
import kotlin.math.roundToInt

/**
 * The parts of the car seen from above, in the viewport units of the author's former `ic_tech_car_top` (kept as `fork_car_top`)
 * (160 × 260). Wheels as `TechTyres` draws them; doors, lids and seats sit inside the outline.
 */
internal object CarOutline {
    const val W = 160f
    const val H = 260f

    /** FL, FR, RL, RR. */
    val wheels: List<Rect> = listOf(
        Rect(0f, 42f, 22f, 90f), Rect(138f, 42f, 160f, 90f),
        Rect(0f, 170f, 22f, 220f), Rect(138f, 170f, 160f, 220f),
    )

    /** FL, FR, RL, RR: segments along the sides, inside the body (its sides run at x 16…17 / 143…144). */
    val doors: List<Rect> = listOf(
        Rect(18f, 96f, 24f, 130f), Rect(136f, 96f, 142f, 130f),
        Rect(18f, 134f, 24f, 168f), Rect(136f, 134f, 142f, 168f),
    )

    /** The front and rear end caps, inside the nose and tail curves. */
    val frunk: Rect = Rect(48f, 10f, 112f, 24f)
    val trunk: Rect = Rect(48f, 236f, 112f, 250f)

    /** FL, FR, RL, RM, RR, under the glass roof (x 42…118, y 114…176). */
    val seats: List<Rect> = listOf(
        Rect(46f, 116f, 74f, 142f), Rect(86f, 116f, 114f, 142f),
        Rect(44f, 150f, 66f, 174f), Rect(69f, 150f, 91f, 174f), Rect(94f, 150f, 116f, 174f),
    )

    /** The lock sign in the middle of the roof. */
    val lock: Rect = Rect(62f, 126f, 98f, 162f)

    /** Where the side labels sit (y): by the axles, by the doors. */
    val axleY: List<Float> = listOf(66f, 195f)
    val doorY: List<Float> = listOf(113f, 151f)

    /** The glass of the drawing (windscreen, rear window, roof), drawn again over the tinted silhouette. */
    val glass: List<String> = listOf(
        "M-44,84C-30,74 30,74 44,84L40,112C20,106 -20,106 -40,112Z",
        "M-40,178C-20,184 20,184 40,178L44,204C30,212 -30,212 -44,204Z",
        "M-38,118C-20,114 20,114 38,118L38,172C20,176 -20,176 -38,172Z",
    )
}

/** How a part of the schema is marked. */
internal enum class Mark { OK, OPEN, ALERT, EMPTY, UNKNOWN }

/** A door: 1.0 open, 0.0 closed, anything else unknown (never «closed» by default). */
internal fun doorMark(v: Double?): Mark = when (v) {
    1.0 -> Mark.OPEN
    0.0 -> Mark.OK
    else -> Mark.UNKNOWN
}

/** A lid (trunk, frunk, hood): open, closed or unknown. */
internal fun lidMark(v: MetricValue?): Mark = when ((v as? MetricValue.Flag)?.on) {
    true -> Mark.OPEN
    false -> Mark.OK
    null -> Mark.UNKNOWN
}

/** The cabin summary's icon: unknown neutral, all buckled fine, any unbuckled an alert. */
internal fun beltsMark(unbuckled: Int?): Mark = when {
    unbuckled == null -> Mark.UNKNOWN
    unbuckled == 0 -> Mark.OK
    else -> Mark.ALERT
}

internal fun seatMark(s: SeatState): Mark = when (s) {
    SeatState.BUCKLED, SeatState.OCCUPIED -> Mark.OK
    SeatState.UNBUCKLED -> Mark.ALERT
    SeatState.EMPTY -> Mark.EMPTY
    SeatState.UNKNOWN -> Mark.UNKNOWN
}

/** The four tyres by pressure (kPa): unknown, deviating from the others by the author's 10 % ([Mark.OPEN]), or fine. */
internal fun tyreMarks(kpa: List<Double?>): List<Mark> {
    val dev = TechPanelVisuals.tyreDeviates(kpa.map { it?.roundToInt() })
    return kpa.mapIndexed { i, v ->
        when {
            v == null -> Mark.UNKNOWN
            dev.getOrElse(i) { false } -> Mark.OPEN
            else -> Mark.OK
        }
    }
}

/** The skin colour of a [Mark] (EMPTY at 0.3 alpha). */
internal fun markColor(m: Mark): Color {
    val p = SkinState.palette
    return when (m) {
        Mark.OK -> p.accentGreen
        Mark.OPEN -> p.socYellow
        Mark.ALERT -> p.socRed
        Mark.EMPTY -> p.textMuted.copy(alpha = EMPTY_ALPHA)
        Mark.UNKNOWN -> p.cardBorder
    }
}

/** One side label: its lines (text, colour), at a viewport [y] beside the car, on the [left] or right. */
internal class SideLabel(val y: Float, val left: Boolean, val lines: List<Pair<String, Color>>)

/**
 * The car outline fitted into the space and centred: the author's silhouette tinted [SkinState] `textMuted`,
 * its glass, then [overlay] in viewport units (k = px per unit). With [labels] the car keeps at most
 * [CAR_SHARE_WITH_LABELS] of the width and the labels stand beside it at their y.
 */
@Composable
internal fun CarSchema(
    modifier: Modifier,
    labels: List<SideLabel>,
    overlay: DrawScope.(k: Float) -> Unit,
    centre: @Composable BoxScope.(unitDp: Float) -> Unit = {},
) {
    val p = SkinState.palette
    val glass = remember { CarOutline.glass.map { PathParser().parsePathString(it).toPath() } }
    BoxWithConstraints(modifier) {
        val maxCarW = if (labels.isEmpty()) maxWidth.value else maxWidth.value * CAR_SHARE_WITH_LABELS
        val carH = minOf(maxHeight.value, maxCarW * CarOutline.H / CarOutline.W)
        val carW = carH * CarOutline.W / CarOutline.H
        val unit = carH / CarOutline.H
        val body = p.textMuted
        val glassColor = p.cardSurface
        Box(Modifier.align(Alignment.Center).size(carW.dp, carH.dp)) {
            Image(
                painterResource(R.drawable.fork_car_top), contentDescription = null,
                colorFilter = ColorFilter.tint(body.copy(alpha = BODY_ALPHA)),
                modifier = Modifier.fillMaxSize(),
            )
            Canvas(Modifier.fillMaxSize()) {
                val k = size.width / CarOutline.W
                withTransform({ scale(k, k, Offset.Zero); translate(CarOutline.W / 2f, 0f) }) {
                    for (g in glass) drawPath(g, glassColor, alpha = GLASS_ALPHA)
                }
                overlay(k)
            }
            centre(unit)
        }
        if (labels.isNotEmpty()) {
            val left0 = (maxWidth.value - carW) / 2f
            val sideW = (left0 - LABEL_GAP_DP).coerceAtLeast(0f)
            val top0 = (maxHeight.value - carH) / 2f
            val lineDp = (carH * LABEL_LINE_SHARE).coerceIn(LABEL_MIN_DP, LABEL_MAX_DP)
            for (l in labels) {
                val h = lineDp * l.lines.size
                val y = (top0 + l.y * unit - h / 2f).coerceIn(0f, (maxHeight.value - h).coerceAtLeast(0f))
                val x = if (l.left) 0f else left0 + carW + LABEL_GAP_DP
                SideText(l, Modifier.offset(x.dp, y.dp).size(sideW.dp, h.dp), lineDp)
            }
        }
    }
}

@Composable
private fun SideText(l: SideLabel, modifier: Modifier, lineDp: Float) {
    val sp = lineDp / LABEL_TEXT_FACTOR
    Column(modifier) {
        for ((text, color) in l.lines) {
            Box(
                Modifier.fillMaxWidth().height(lineDp.dp),
                contentAlignment = if (l.left) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                FitText(
                    text = text,
                    style = brickNumber(text, sp / K, color, hero = false),
                    maxSize = sp / K, minSize = minOf(sp, MIN_LABEL_SP) / K, modifier = Modifier,
                )
            }
        }
    }
}

/** [r] (viewport) filled in [m]'s colour; OK a little softer so what is open or wrong stands out. */
internal fun DrawScope.markRect(r: Rect, k: Float, m: Mark, color: Color, radius: Float = PART_RADIUS) {
    val a = if (m == Mark.OK) OK_ALPHA else 1f
    drawRoundRect(color, Offset(r.left * k, r.top * k), Size(r.width * k, r.height * k), CornerRadius(radius * k), alpha = a)
}

/** The four wheels, each in its colour. */
internal fun DrawScope.drawWheels(k: Float, colors: List<Color>, marks: List<Mark>) {
    CarOutline.wheels.forEachIndexed { i, r -> markRect(r, k, marks[i], colors[i], WHEEL_RADIUS) }
}

/** A [Dp] from viewport units at [unitDp] per unit. */
internal fun vp(units: Float, unitDp: Float): Dp = (units * unitDp).dp

private const val EMPTY_ALPHA = 0.3f
private const val OK_ALPHA = 0.75f
private const val BODY_ALPHA = 0.35f
private const val GLASS_ALPHA = 0.55f
private const val PART_RADIUS = 3f
private const val WHEEL_RADIUS = 6f

/** With side labels the car takes at most this share of the width. */
private const val CAR_SHARE_WITH_LABELS = 0.42f
private const val LABEL_GAP_DP = 6f
private const val LABEL_LINE_SHARE = 0.12f
private const val LABEL_MIN_DP = 14f
private const val LABEL_MAX_DP = 36f
private const val LABEL_TEXT_FACTOR = 1.3f
private const val MIN_LABEL_SP = 9f
