@file:Suppress("TooManyFunctions") // the brick, its shared panel frame and small pure helpers

package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.home.graphite.rememberGrLang
import com.bydmate.app.ui.home.graphite.words
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.BrickTypeSpec
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.PanelShow
import com.bydmate.bricks.TripLite
import com.bydmate.bricks.enabledKeys
import com.bydmate.bricks.groupView
import com.bydmate.bricks.isGraphView
import com.bydmate.bricks.periodEvents
import com.bydmate.bricks.periodShow
import com.bydmate.bricks.sizeOf
import com.bydmate.bricks.weekPer100
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** When a trip of the period's lines started: the time today, «вчера», or the date. */
internal sealed interface EventDay {
    data class Today(val hhmm: String) : EventDay
    object Yesterday : EventDay
    data class Date(val ddmm: String) : EventDay
}

/** [startMs] against [today] in [zone]: `HH:mm` today, yesterday, else `dd.MM`. */
internal fun eventDay(startMs: Long, today: LocalDate, zone: ZoneId): EventDay {
    val t = Instant.ofEpochMilli(startMs).atZone(zone)
    return when (t.toLocalDate()) {
        today -> EventDay.Today(String.format(Locale.ROOT, "%02d:%02d", t.hour, t.minute))
        today.minusDays(1) -> EventDay.Yesterday
        else -> EventDay.Date(String.format(Locale.ROOT, "%02d.%02d", t.dayOfMonth, t.monthValue))
    }
}

/** The heights (dp) of a panel's parts: the status line, the metric cells, the week strip and one text line. */
internal class PanelSplit(val status: Float, val cells: Float, val week: Float, val line: Float)

internal fun panelSplit(totalDp: Float, status: Boolean, week: Boolean, lines: Int): PanelSplit {
    val line = if (lines > 0) (totalDp * LINE_SHARE).coerceIn(LINE_MIN_DP, LINE_MAX_DP) else 0f
    val st = if (status) (totalDp * STATUS_SHARE).coerceIn(STATUS_MIN_DP, STATUS_MAX_DP) else 0f
    val wk = if (week) totalDp * WEEK_SHARE else 0f
    return PanelSplit(st, (totalDp - st - wk - line * lines).coerceAtLeast(0f), wk, line)
}

/**
 * «Сегодня / период» (Ruling 13): at 1×1..3×1 the standard group; larger, [periodShow]'s cells (the
 * first one the hero), the week's kWh/100 km per day and the latest trips. The trips and the currency
 * are collected only by a size that draws them.
 */
@Composable
fun PeriodBrick(instance: BrickInstance, spec: BrickTypeSpec, values: Map<String, MetricValue?>) {
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val show = periodShow(size)
    if (show == null) {
        BrickCard { GroupBody(instance, spec, values) }
        return
    }
    val data = LocalBrickData.current
    val needTrips = show.week || show.lines > 0
    val tripsFlow = remember(data, needTrips) { if (needTrips && data != null) data.weekTrips else NO_TRIPS }
    val currencyFlow = remember(data, needTrips) { if (needTrips && data != null) data.currency else NO_CURRENCY }
    val trips by tripsFlow.collectAsStateWithLifecycle(emptyList())
    val currency by currencyFlow.collectAsStateWithLifecycle("")
    PanelFrame(instance, spec, values, show, status = null) { split ->
        if (!needTrips) return@PanelFrame
        val today by rememberToday()
        val zone = remember(today) { ZoneId.systemDefault() }
        if (show.week) {
            val per100 = remember(trips, today, zone) { weekPer100(trips, today, zone) }
            WeekStrip(per100, today, Modifier.fillMaxWidth().height(split.week.dp).padding(top = PANEL_GAP))
        }
        if (show.lines > 0) {
            val events = remember(trips, show.lines) { periodEvents(trips, show.lines) }
            val p = SkinState.palette
            if (events.isEmpty()) {
                PanelLine(stringResource(R.string.bricks_period_none), p.textMuted, split.line)
            }
            for (e in events) PanelLine(eventText(e, today, zone, currency), p.textPrimary, split.line)
        }
    }
}

/** One trip line: when · km · litres (when burnt) · cost. */
@Composable
private fun eventText(e: TripLite, today: LocalDate, zone: ZoneId, currency: String): String {
    val w = rememberGrLang().words
    val yesterday = stringResource(R.string.bricks_event_yesterday)
    val locale = Locale.getDefault()
    val whenText = when (val d = eventDay(e.startMs, today, zone)) {
        is EventDay.Today -> d.hhmm
        EventDay.Yesterday -> yesterday
        is EventDay.Date -> d.ddmm
    }
    val parts = mutableListOf(whenText)
    parts += e.km?.let { String.format(locale, "%.1f", it) + w.unitGap + w.km } ?: DASH
    e.liters?.takeIf { it > 0.0 }?.let { parts += String.format(locale, "%.1f", it) + w.unitGap + w.litre }
    e.cost?.let { parts += moneyText(it, currency, locale) }
    return parts.joinToString(" · ")
}

/** Today's local date, moved on just after each midnight. */
@Composable
private fun rememberToday(): State<LocalDate> = produceState(remember { LocalDate.now() }) {
    while (true) {
        val now = ZonedDateTime.now()
        val next = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        delay(Duration.between(now, next).toMillis() + MIDNIGHT_SLACK_MS)
        value = LocalDate.now()
    }
}

/**
 * The frame of the panel bricks: the card, the header (title, «+N» for the enabled metrics that do not
 * fit), an optional [status] line, then [PanelShow.cells] metric cells (the hero first, larger), then
 * [below] (the week strip, the lines). The cells stand in one row when each gets ≥ [ROW_CELL_MIN_DP],
 * else the hero sits over a row of the others, as in the standard group.
 */
@Composable
@Suppress("LongParameterList")
internal fun PanelFrame(
    instance: BrickInstance,
    spec: BrickTypeSpec,
    values: Map<String, MetricValue?>,
    show: PanelShow,
    status: (@Composable (heightDp: Float) -> Unit)?,
    below: @Composable ColumnScope.(PanelSplit) -> Unit,
) {
    val isPhev = LocalBricksPhev.current
    val leopard5 = LocalBricksLeopard5.current
    val s = instance.settings
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val enabled = remember(s, spec, isPhev, leopard5) { enabledKeys(s, spec, isPhev, leopard5) }
    val shown = remember(enabled, s.hero, show.cells) {
        val hero = s.hero?.takeIf { it in enabled }
        (listOfNotNull(hero) + enabled.filter { it != hero }).take(show.cells)
    }
    val tick = if (shown.any { isGraphView(groupView(s, spec, it, size)) }) rememberGraphTick() else null
    BrickCard {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
            BrickHeader(s.title ?: stringResource(brickTitleRes(instance.typeId)), enabled.size - shown.size)
            Spacer(Modifier.height(6.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val split = panelSplit(maxHeight.value, status != null, show.week, show.lines)
                val width = maxWidth.value
                Column(Modifier.fillMaxSize()) {
                    status?.invoke(split.status)
                    PanelCells(shown, values, instance, spec, size, split.cells, width, tick)
                    below(split)
                }
            }
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun PanelCells(
    keys: List<String>,
    values: Map<String, MetricValue?>,
    instance: BrickInstance,
    spec: BrickTypeSpec,
    size: BrickSize,
    heightDp: Float,
    widthDp: Float,
    tick: State<Long>?,
) {
    if (keys.isEmpty() || heightDp <= 0f) {
        Spacer(Modifier.height(heightDp.coerceAtLeast(0f).dp))
        return
    }
    val s = instance.settings
    @Composable
    fun cell(key: String, hero: Boolean, h: Float, modifier: Modifier) = MetricCell(
        key, values[key], groupView(s, spec, key, size), s.thresholds[key], hero = hero,
        heightDp = h, tick = tick, modifier = modifier,
    )
    val oneRow = keys.size == 1 || widthDp / keys.size >= ROW_CELL_MIN_DP
    if (oneRow) {
        Row(Modifier.fillMaxWidth().height(heightDp.dp), horizontalArrangement = Arrangement.spacedBy(COL_GAP)) {
            keys.forEachIndexed { i, key ->
                cell(key, i == 0, heightDp, Modifier.weight(if (i == 0) HERO_WEIGHT else 1f).fillMaxHeight())
            }
        }
    } else {
        val heroH = heightDp * HERO_SHARE
        val smallH = heightDp - heroH
        cell(keys.first(), true, heroH, Modifier.fillMaxWidth().height(heroH.dp))
        Row(
            Modifier.fillMaxWidth().height(smallH.dp).padding(top = PANEL_GAP),
            horizontalArrangement = Arrangement.spacedBy(COL_GAP),
        ) {
            for (key in keys.drop(1)) cell(key, false, smallH - PANEL_GAP.value, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** One line of text [heightDp] tall in [color], shrunk to fit the width. */
@Composable
internal fun PanelLine(text: String, color: androidx.compose.ui.graphics.Color, heightDp: Float) {
    val sp = heightDp / LINE_TEXT_FACTOR
    FitText(
        text = text,
        style = brickText(color, FontWeight.Medium),
        maxSize = sp / K, minSize = minOf(sp, MIN_LINE_SP) / K,
        modifier = Modifier.fillMaxWidth().height(heightDp.dp).padding(top = 2.dp),
    )
}

/**
 * The week strip: its caption, seven bars of kWh/100 km (oldest first, today last and brightest), each
 * under its weekday; a day without a usable trip is a faint stub.
 */
@Composable
private fun WeekStrip(per100: List<Double?>, today: LocalDate, modifier: Modifier) {
    val p = SkinState.palette
    val w = rememberGrLang().words
    val days = remember(today, w) { List(WEEK) { w.weekdays[today.minusDays((WEEK - 1 - it).toLong()).dayOfWeek.value - 1] } }
    BoxWithConstraints(modifier) {
        val textDp = (maxHeight.value * WEEK_TEXT_SHARE).coerceIn(WEEK_TEXT_MIN_DP, WEEK_TEXT_MAX_DP)
        val sp = textDp / LINE_TEXT_FACTOR
        Column(Modifier.fillMaxSize()) {
            FitText(
                text = stringResource(R.string.bricks_period_week),
                style = brickText(p.textMuted, FontWeight.Medium),
                maxSize = sp / K, minSize = minOf(sp, MIN_LINE_SP) / K, modifier = Modifier.fillMaxWidth().height(textDp.dp),
            )
            val bar = p.accentGreen
            val stub = p.cardBorder
            Canvas(Modifier.fillMaxWidth().weight(1f).padding(vertical = 3.dp)) {
                val max = per100.filterNotNull().maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
                val slot = size.width / WEEK
                val bw = slot * BAR_SHARE
                val r = CornerRadius(bw / 4f)
                per100.forEachIndexed { i, v ->
                    val x = slot * i + (slot - bw) / 2f
                    if (v == null) {
                        val h = minOf(STUB_DP.dp.toPx(), size.height)
                        drawRoundRect(stub, Offset(x, size.height - h), Size(bw, h), r, alpha = STUB_ALPHA)
                    } else {
                        val h = (v / max).toFloat().coerceIn(0f, 1f) * size.height
                        val hh = maxOf(h, minOf(STUB_DP.dp.toPx(), size.height))
                        drawRoundRect(bar, Offset(x, size.height - hh), Size(bw, hh), r, alpha = if (i == WEEK - 1) 1f else PAST_ALPHA)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().height(textDp.dp)) {
                days.forEachIndexed { i, d ->
                    FitText(
                        text = d,
                        style = brickText(if (i == WEEK - 1) p.textSecondary else p.textMuted, FontWeight.Medium)
                            .copy(textAlign = TextAlign.Center),
                        maxSize = sp / K, minSize = minOf(sp, MIN_LINE_SP) / K, modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private val NO_TRIPS: Flow<List<TripLite>> = flowOf(emptyList())
private val NO_CURRENCY: Flow<String> = flowOf("")

private const val WEEK = 7
private const val MIDNIGHT_SLACK_MS = 1_000L

/** Text lines are about this much taller than their font (sp). */
private const val LINE_TEXT_FACTOR = 1.3f
private const val MIN_LINE_SP = 9f
private const val LINE_SHARE = 0.075f
private const val LINE_MIN_DP = 18f
private const val LINE_MAX_DP = 30f
private const val STATUS_SHARE = 0.16f
private const val STATUS_MIN_DP = 22f
private const val STATUS_MAX_DP = 40f
private const val WEEK_SHARE = 0.30f
private const val WEEK_TEXT_SHARE = 0.18f
private const val WEEK_TEXT_MIN_DP = 12f
private const val WEEK_TEXT_MAX_DP = 24f
private const val BAR_SHARE = 0.55f
private const val STUB_DP = 3f
private const val STUB_ALPHA = 0.5f
private const val PAST_ALPHA = 0.55f

/** The hero's share of the cells' height when it sits over the others; its width weight in one row. */
private const val HERO_SHARE = 0.58f
private const val HERO_WEIGHT = 1.4f

/** Least width (dp) per cell for all cells to stand in one row. */
private const val ROW_CELL_MIN_DP = 120f
internal val PANEL_GAP = 6.dp
private val COL_GAP = 16.dp
