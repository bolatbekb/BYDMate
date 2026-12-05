@file:Suppress("TooManyFunctions") // the brick and its three schemas, each split into small parts

package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.BrickTypeSpec
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.MultiSummary
import com.bydmate.bricks.SchemaPart
import com.bydmate.bricks.TYRES_GRID
import com.bydmate.bricks.Thresholds
import com.bydmate.bricks.bodyOpen
import com.bydmate.bricks.enabledKeys
import com.bydmate.bricks.multiSummary
import com.bydmate.bricks.schemaShow
import com.bydmate.bricks.seatState
import com.bydmate.bricks.sizeOf

/**
 * «Шины», «Кузов», «Салон» (Ruling 12), by [schemaShow]: at 1×1..3×1 the standard group; body and cabin
 * at S and 4×2 a summary line; larger, the car outline with its parts marked. Only enabled metrics are drawn;
 * an unknown part is neutral, never «closed» or «fine».
 */
@Composable
fun SchemaBrick(instance: BrickInstance, spec: BrickTypeSpec, values: Map<String, MetricValue?>) {
    val size = sizeOf(instance.rect) ?: BrickSize.M
    // The «Сетка» look shows the four wheels at every size (its own adaptive layout), so it skips the group
    // summary the schema falls back to on the small sizes — that is where the plain tile reads as just a range.
    val gridTyres = instance.typeId == BrickTypes.TYRES && instance.designId == TYRES_GRID
    val show = schemaShow(instance.typeId, size)
    if (show.part == SchemaPart.GROUP && !gridTyres) {
        BrickCard { GroupBody(instance, spec, values) }
        return
    }
    val isPhev = LocalBricksPhev.current
    val leopard5 = LocalBricksLeopard5.current
    val s = instance.settings
    val enabled = remember(s, spec, isPhev, leopard5) { enabledKeys(s, spec, isPhev, leopard5).toSet() }
    val shown = remember(values, enabled) { values.filterKeys { it in enabled } }
    val tiny = size == BrickSize.C1x1
    BrickCard {
        Column(Modifier.fillMaxSize().padding(horizontal = if (tiny) 8.dp else 18.dp, vertical = if (tiny) 8.dp else 14.dp)) {
            if (!tiny) {
                BrickHeader(s.title ?: stringResource(brickTitleRes(instance.typeId)), 0)
                Spacer(Modifier.height(6.dp))
            }
            val body = Modifier.fillMaxWidth().weight(1f)
            when {
                gridTyres -> TyresGridTile(size, enabled, shown, s.thresholds["tyre.temp"], body)
                show.part == SchemaPart.SUMMARY && instance.typeId == BrickTypes.CABIN -> CabinSummary(enabled, shown, body)
                show.part == SchemaPart.SUMMARY -> BodySummary(enabled, shown, body)
                instance.typeId == BrickTypes.TYRES -> TyresSchema(enabled, shown, s.thresholds["tyre.temp"], show.more, body)
                instance.typeId == BrickTypes.BODY -> BodySchema(enabled, shown, show.more, body)
                else -> CabinSchema(enabled, shown, show.more, body)
            }
        }
    }
}

private fun multi(values: Map<String, MetricValue?>, key: String, n: Int): List<Double?> =
    (values[key] as? MetricValue.Multi)?.v.let { v -> List(n) { v?.getOrNull(it) } }

/** The text of one position of a multi metric, in the metric's own unit (bar/psi, °). */
@Composable
private fun oneText(key: String, v: Double?): String = metricText(key, v?.let { MetricValue.Multi(listOf(it)) })

/** The lock: green locked, yellow unlocked, muted unknown. */
@Composable
private fun lockLook(v: MetricValue?): Pair<ImageVector, Color> {
    val p = SkinState.palette
    return when ((v as? MetricValue.Flag)?.on) {
        true -> Icons.Outlined.Lock to p.accentGreen
        false -> Icons.Outlined.LockOpen to p.socYellow
        null -> Icons.Outlined.Lock to p.textMuted
    }
}

// ---- summaries (S, 4×2) ----

@Composable
private fun BodySummary(enabled: Set<String>, values: Map<String, MetricValue?>, modifier: Modifier) {
    val p = SkinState.palette
    val open = bodyOpen(values)
    val text = when {
        open == null -> DASH
        open == 0 -> stringResource(R.string.bricks_body_all_closed)
        else -> stringResource(R.string.bricks_body_open, open)
    }
    val color = when {
        open == null -> p.textMuted
        open == 0 -> p.textPrimary
        else -> p.socYellow
    }
    val lock = values["body.lock"]
    val (icon, tint) = lockLook(lock)
    val under = if ("body.lock" in enabled) metricText("body.lock", lock) else null
    SummaryBox(modifier, { m -> Icon(icon, contentDescription = null, tint = tint, modifier = m) }, text, color, under)
}

@Composable
private fun CabinSummary(enabled: Set<String>, values: Map<String, MetricValue?>, modifier: Modifier) {
    val p = SkinState.palette
    val unbuckled = (values["cabin.belts"] as? MetricValue.Multi)
        ?.let { multiSummary("cabin.belts", it) as? MultiSummary.Count }?.n
    val text = when {
        unbuckled == null -> DASH
        unbuckled == 0 -> stringResource(R.string.bricks_cabin_all_buckled)
        else -> stringResource(R.string.bricks_cabin_unbuckled, unbuckled)
    }
    val color = when {
        unbuckled == null -> p.textMuted
        unbuckled == 0 -> p.textPrimary
        else -> p.socRed
    }
    val tint = when (beltsMark(unbuckled)) {
        Mark.UNKNOWN -> p.textMuted
        Mark.OK -> p.accentGreen
        else -> p.socRed
    }
    val under = if ("cabin.seats" in enabled) metricText("cabin.seats", values["cabin.seats"]) else null
    SummaryBox(
        modifier,
        { m -> Icon(painterResource(R.drawable.gr_ic_seat), contentDescription = null, tint = tint, modifier = m) },
        text, color, under,
    )
}

/** The icon and the status line, the second fact under it. */
@Composable
private fun SummaryBox(
    modifier: Modifier,
    icon: @Composable (Modifier) -> Unit,
    text: String,
    color: Color,
    under: String?,
) {
    val p = SkinState.palette
    BoxWithConstraints(modifier) {
        val lineDp = (maxHeight.value * SUMMARY_LINE_SHARE).coerceIn(SUMMARY_MIN_DP, SUMMARY_MAX_DP)
        val sp = lineDp / TEXT_FACTOR
        val underDp = lineDp * UNDER_RATIO
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            Row(Modifier.fillMaxWidth().height(lineDp.dp), verticalAlignment = Alignment.CenterVertically) {
                icon(Modifier.size((lineDp * ICON_RATIO).dp))
                Spacer(Modifier.width(10.dp))
                FitText(
                    text = text, style = brickText(color, FontWeight.SemiBold),
                    maxSize = sp / K, minSize = minOf(sp, MIN_SP) / K, modifier = Modifier.weight(1f),
                )
            }
            if (under != null) {
                val usp = underDp / TEXT_FACTOR
                FitText(
                    text = under, style = brickText(p.textMuted, FontWeight.Medium),
                    maxSize = usp / K, minSize = minOf(usp, MIN_SP) / K,
                    modifier = Modifier.fillMaxWidth().height(underDp.dp).padding(top = 4.dp),
                )
            }
        }
    }
}

// ---- schemas ----

@Composable
private fun TyresSchema(
    enabled: Set<String>,
    values: Map<String, MetricValue?>,
    tempRule: Thresholds?,
    more: Boolean,
    modifier: Modifier,
) {
    val p = SkinState.palette
    val hasP = "tyre.pressure" in enabled
    val hasT = "tyre.temp" in enabled && (more || !hasP)
    val kpa = multi(values, "tyre.pressure", 4)
    val temp = multi(values, "tyre.temp", 4)
    val marks = if (hasP) tyreMarks(kpa) else List(4) { Mark.UNKNOWN }
    val colors = marks.map { markColor(it) }
    val labels = List(4) { i ->
        val lines = buildList {
            if (hasP) add(oneText("tyre.pressure", kpa[i]) to if (marks[i] == Mark.OPEN) p.socYellow else p.textPrimary)
            if (hasT) {
                val tColor = temp[i]?.let { metricColor("tyre.temp", tempRule, MetricValue.Num(it), BricksHomeSettings.colorful) }
                add(oneText("tyre.temp", temp[i]) to (tColor ?: p.textSecondary))
            }
        }
        SideLabel(CarOutline.axleY[i / 2], i % 2 == 0, lines)
    }.filter { it.lines.isNotEmpty() }
    CarSchema(modifier, labels, overlay = { k -> drawWheels(k, colors, marks) })
}

/**
 * «Сетка»: the four wheels as a 2×2 of cards (FL, FR / RL, RR), each a big pressure value in its
 * status colour with a small temperature line, a thin status bar on the left; a deviating wheel is
 * tinted. Pressure is shown when enabled, else the temperature carries the card.
 */
/** «Сетка»: the four wheels at every size — a 2×2 grid, a 1×4 strip on the wide rows, the worst one on the tiny tiles. */
@Composable
private fun TyresGridTile(
    size: BrickSize,
    enabled: Set<String>,
    values: Map<String, MetricValue?>,
    tempRule: Thresholds?,
    modifier: Modifier,
) {
    val hasP = "tyre.pressure" in enabled
    val hasT = "tyre.temp" in enabled
    val kpa = multi(values, "tyre.pressure", 4)
    val temp = multi(values, "tyre.temp", 4)
    val marks = if (hasP) tyreMarks(kpa) else List(4) { Mark.UNKNOWN }
    when {
        size == BrickSize.C1x1 || size == BrickSize.C2x1 ->
            TyresWorst(wheelLooks(hasP, hasT, kpa, temp, marks, tempRule, short = false), marks, modifier)
        size == BrickSize.C3x1 || size == BrickSize.C5x1 ->
            TyresStrip(wheelLooks(hasP, hasT, kpa, temp, marks, tempRule, short = true), modifier)
        else ->
            TyresGrid2x2(wheelLooks(hasP, hasT, kpa, temp, marks, tempRule, short = false), modifier)
    }
}

/** One wheel's drawn text and colours. */
@Suppress("LongParameterList") // a small holder: name, value and sub lines, each with its colour, plus the bar
private class WheelLook(
    val name: String, val value: String, val valueColor: Color,
    val sub: String?, val subColor: Color, val barColor: Color, val problem: Boolean,
)

/** The four wheels (FL, FR, RL, RR): pressure is the hero in its deviation colour, temperature its own thermometer line. */
@Composable
private fun wheelLooks(
    hasP: Boolean,
    hasT: Boolean,
    kpa: List<Double?>,
    temp: List<Double?>,
    marks: List<Mark>,
    tempRule: Thresholds?,
    short: Boolean,
): List<WheelLook> {
    val p = SkinState.palette
    val names = if (short) {
        listOf(R.string.bricks_tyre_fl_s, R.string.bricks_tyre_fr_s, R.string.bricks_tyre_rl_s, R.string.bricks_tyre_rr_s)
    } else {
        listOf(R.string.bricks_tyre_fl, R.string.bricks_tyre_fr, R.string.bricks_tyre_rl, R.string.bricks_tyre_rr)
    }
    return List(4) { i ->
        val pColor = markColor(marks[i])
        val tColor = temp[i]?.let { metricColor("tyre.temp", tempRule, MetricValue.Num(it), BricksHomeSettings.colorful) } ?: p.textSecondary
        val value = if (hasP) oneText("tyre.pressure", kpa[i]) else if (hasT) oneText("tyre.temp", temp[i]) else DASH
        WheelLook(
            name = stringResource(names[i]), value = value, valueColor = if (hasP) pColor else tColor,
            sub = if (hasP && hasT) oneText("tyre.temp", temp[i]) else null,
            subColor = tColor, barColor = pColor, problem = marks[i] == Mark.OPEN,
        )
    }
}

/** Medium and large: the four wheels in a 2×2 grid. */
@Composable
private fun TyresGrid2x2(w: List<WheelLook>, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TYRE_GRID_GAP)) {
        for (row in 0 until 2) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(TYRE_GRID_GAP)) {
                for (col in 0 until 2) WheelCard(w[row * 2 + col], Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/** The wide strips (3×1, 5×1): the four wheels in one row with short names. */
@Composable
private fun TyresStrip(w: List<WheelLook>, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(TYRE_GRID_GAP)) {
        for (i in 0 until 4) WheelCard(w[i], Modifier.weight(1f).fillMaxHeight())
    }
}

/** The tiny tiles (1×1, 2×1): the worst wheel large, with a 2×2 cluster of the four status dots beside it. */
@Composable
private fun TyresWorst(w: List<WheelLook>, marks: List<Mark>, modifier: Modifier) {
    val worst = marks.indexOfFirst { it == Mark.OPEN }.takeIf { it >= 0 } ?: 0
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        WheelCard(w[worst], Modifier.weight(1f).fillMaxHeight())
        Spacer(Modifier.width(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(TYRE_DOT_GAP)) {
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(TYRE_DOT_GAP)) {
                    for (col in 0 until 2) Box(Modifier.size(TYRE_DOT).background(w[row * 2 + col].barColor, CircleShape))
                }
            }
        }
    }
}

/** One wheel: the status bar, the name over the big pressure and a readable temperature line; a problem wheel is tinted. */
@Composable
private fun WheelCard(w: WheelLook, modifier: Modifier) {
    val p = SkinState.palette
    val shape = LocalBrickSkin.current.key
    val border = if (w.problem) w.barColor.copy(alpha = TYRE_TINT_BORDER_ALPHA) else p.cardBorder
    val bg = if (w.problem) w.barColor.copy(alpha = TYRE_TINT_BG_ALPHA) else p.cardSurfaceElevated
    Box(modifier.background(bg, shape).border(1.dp, border, shape)) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(TYRE_CARD_PAD)) {
            val nameDp = (maxHeight.value * TYRE_NAME_SHARE).coerceIn(TYRE_NAME_MIN, TYRE_NAME_MAX)
            val valueDp = (maxHeight.value * TYRE_VALUE_SHARE).coerceIn(TYRE_VALUE_MIN, TYRE_VALUE_MAX)
            val subDp = (maxHeight.value * TYRE_SUB_SHARE).coerceIn(TYRE_SUB_MIN, TYRE_SUB_MAX)
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(TYRE_BAR_W).fillMaxHeight(TYRE_BAR_SHARE).background(w.barColor, RoundedCornerShape(TYRE_BAR_W / 2)))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    val nameSp = nameDp / TEXT_FACTOR
                    FitText(
                        text = w.name, style = brickText(p.textMuted, FontWeight.Medium),
                        maxSize = nameSp / K, minSize = minOf(nameSp, MIN_SP) / K, modifier = Modifier.fillMaxWidth(),
                    )
                    FitText(
                        text = w.value, style = brickNumber(w.value, valueDp / K, w.valueColor, hero = true),
                        maxSize = valueDp / K, minSize = minOf(valueDp, TYRE_VALUE_MIN) / K, modifier = Modifier.fillMaxWidth(),
                    )
                    if (w.sub != null) {
                        val subSp = subDp / TEXT_FACTOR
                        FitText(
                            text = w.sub, style = brickText(w.subColor, FontWeight.SemiBold),
                            maxSize = subSp / K, minSize = minOf(subSp, MIN_SP) / K, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BodySchema(enabled: Set<String>, values: Map<String, MetricValue?>, more: Boolean, modifier: Modifier) {
    val p = SkinState.palette
    val doors = if ("body.doors" in enabled) multi(values, "body.doors", 4).map(::doorMark) else null
    val frunk = if ("body.frunk" in enabled) lidMark(values["body.frunk"]) else null
    val trunk = if ("body.trunk" in enabled) lidMark(values["body.trunk"]) else null
    val doorColors = doors?.map { markColor(it) }
    val frunkColor = frunk?.let { markColor(it) }
    val trunkColor = trunk?.let { markColor(it) }
    val wheel = p.cardBorder
    val windows = if (more && "body.windows" in enabled) multi(values, "body.windows", 4) else null
    val pct = rememberNumberText("body.sunroof")
    val labels = windows?.mapIndexed { i, w ->
        SideLabel(CarOutline.doorY[i / 2], i % 2 == 0, listOf((w?.let(pct) ?: DASH) to if ((w ?: 0.0) > 0.0) p.socYellow else p.textSecondary))
    }.orEmpty()
    val hasLock = "body.lock" in enabled
    val (lockIcon, lockTint) = lockLook(values["body.lock"])
    val extra = if (more) listOf("body.sunroof", "body.hood").filter { it in enabled } else emptyList()
    Column(modifier) {
        CarSchema(
            Modifier.fillMaxWidth().weight(1f), labels,
            overlay = { k ->
                drawWheels(k, List(4) { wheel }, List(4) { Mark.UNKNOWN })
                doors?.forEachIndexed { i, m -> markRect(CarOutline.doors[i], k, m, doorColors!![i]) }
                if (frunk != null) markRect(CarOutline.frunk, k, frunk, frunkColor!!)
                if (trunk != null) markRect(CarOutline.trunk, k, trunk, trunkColor!!)
            },
            centre = { u ->
                if (hasLock) {
                    val r = CarOutline.lock
                    Icon(
                        lockIcon, contentDescription = null, tint = lockTint,
                        modifier = Modifier.offset(vp(r.left, u), vp(r.top, u)).size(vp(r.width, u), vp(r.height, u)),
                    )
                }
            },
        )
        for (key in extra) {
            val v = values[key]
            val warn = (v as? MetricValue.Flag)?.on == true || ((v as? MetricValue.Num)?.v ?: 0.0) > 0.0
            PanelLine(
                stringResource(metricLabelRes(key)) + ": " + metricText(key, v),
                if (v == null) p.textMuted else if (warn) p.socYellow else p.textSecondary, EXTRA_LINE_DP,
            )
        }
    }
}

@Composable
private fun CabinSchema(enabled: Set<String>, values: Map<String, MetricValue?>, more: Boolean, modifier: Modifier) {
    val p = SkinState.palette
    val hasBelts = "cabin.belts" in enabled
    val hasSeats = "cabin.seats" in enabled
    val belts = multi(values, "cabin.belts", 5)
    val seats = multi(values, "cabin.seats", 5)
    val marks = if (hasBelts || hasSeats) {
        List(5) { i -> seatMark(seatState(belts[i].takeIf { hasBelts }, seats[i].takeIf { hasSeats }, hasBelts)) }
    } else {
        null
    }
    val colors = marks?.map { markColor(it) }
    val wheel = p.cardBorder
    val lights = if (more) LIGHT_KEYS.filter { it in enabled } else emptyList()
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CarSchema(
            Modifier.weight(1f).fillMaxHeight(), emptyList(),
            overlay = { k ->
                drawWheels(k, List(4) { wheel }, List(4) { Mark.UNKNOWN })
                marks?.forEachIndexed { i, m -> markRect(CarOutline.seats[i], k, m, colors!![i], SEAT_RADIUS) }
            },
        )
        if (lights.isNotEmpty()) {
            Spacer(Modifier.width(12.dp))
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                // The rows shrink to share the height when the card is short; never taller than LIGHT_ROW_DP.
                val rowDp = minOf(LIGHT_ROW_DP, maxHeight.value / lights.size)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    for (key in lights) LightRow(key, values[key], rowDp)
                }
            }
        }
    }
}

/** A light or the wipers: the icon (green on, muted off, faint unknown), the label and the state. */
@Composable
private fun LightRow(key: String, v: MetricValue?, rowDp: Float) {
    val p = SkinState.palette
    val on = (v as? MetricValue.Flag)?.on
    val tint = when (on) {
        true -> p.accentGreen
        false -> p.textMuted
        null -> p.cardBorder
    }
    val icon = if (key == "cabin.wipers") Icons.Outlined.WaterDrop else Icons.Outlined.Lightbulb
    val sp = rowDp / TEXT_FACTOR
    Row(Modifier.fillMaxWidth().height(rowDp.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((rowDp * ICON_RATIO).dp))
        Spacer(Modifier.width(8.dp))
        FitText(
            text = stringResource(metricLabelRes(key)), style = brickText(p.textMuted, FontWeight.Medium),
            maxSize = sp / K, minSize = minOf(sp, MIN_SP) / K, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Box(contentAlignment = Alignment.CenterEnd) {
            FitText(
                text = metricText(key, v), style = brickText(if (on == true) p.textPrimary else p.textSecondary, FontWeight.SemiBold),
                maxSize = sp / K, minSize = minOf(sp, MIN_SP) / K, modifier = Modifier,
            )
        }
    }
}

private val LIGHT_KEYS = listOf("cabin.lowBeam", "cabin.highBeam", "cabin.drl", "cabin.wipers")

private const val TEXT_FACTOR = 1.3f
private const val MIN_SP = 9f
private const val ICON_RATIO = 0.8f
private const val SUMMARY_LINE_SHARE = 0.38f
private const val SUMMARY_MIN_DP = 20f
private const val SUMMARY_MAX_DP = 56f
private const val UNDER_RATIO = 0.6f
private const val EXTRA_LINE_DP = 24f
private const val LIGHT_ROW_DP = 34f
private const val SEAT_RADIUS = 5f

// «Сетка» (TyresGrid): the gaps, the status bar, and the name/value line sizes (dp, by the card's height).
private val TYRE_GRID_GAP = 8.dp
private val TYRE_CARD_PAD = 10.dp
private val TYRE_BAR_W = 4.dp
private val TYRE_DOT = 8.dp
private val TYRE_DOT_GAP = 5.dp
private const val TYRE_BAR_SHARE = 0.7f
private const val TYRE_NAME_SHARE = 0.18f
private const val TYRE_NAME_MIN = 12f
private const val TYRE_NAME_MAX = 20f
private const val TYRE_VALUE_SHARE = 0.40f
private const val TYRE_VALUE_MIN = 22f
private const val TYRE_VALUE_MAX = 64f
private const val TYRE_SUB_SHARE = 0.26f
private const val TYRE_SUB_MIN = 14f
private const val TYRE_SUB_MAX = 34f
private const val TYRE_TINT_BORDER_ALPHA = 0.9f
private const val TYRE_TINT_BG_ALPHA = 0.14f
