@file:Suppress("MatchingDeclarationName") // EventDay is the line model of the period brick file

package com.bydmate.app.ui.home.bricks

import android.text.format.DateFormat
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
import androidx.compose.ui.platform.LocalContext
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
import com.bydmate.bricks.ClockParts
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.PanelShow
import com.bydmate.bricks.TripLite
import com.bydmate.bricks.clockParts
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
    data class Today(val time: ClockParts) : EventDay
    object Yesterday : EventDay
    data class Date(val ddmm: String) : EventDay
}

/** [startMs] against [today] in [zone]: the time today (by the system 12/24-hour [is24]), yesterday, else `dd.MM`. */
internal fun eventDay(startMs: Long, today: LocalDate, zone: ZoneId, is24: Boolean = true): EventDay {
    val t = Instant.ofEpochMilli(startMs).atZone(zone)
    return when (t.toLocalDate()) {
        today -> EventDay.Today(clockParts(t.hour, t.minute, is24))
        today.minusDays(1) -> EventDay.Yesterday
        else -> EventDay.Date(String.format(Locale.ROOT, "%02d.%02d", t.dayOfMonth, t.monthValue))
    }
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
        val context = LocalContext.current
        // the system 12/24-hour setting, re-read whenever the lines or the day change (as the clock does)
        val is24 = remember(trips, today, context) { DateFormat.is24HourFormat(context) }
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
            for (e in events) PanelLine(eventText(e, today, zone, is24, currency), p.textPrimary, split.line)
        }
    }
}

/** One trip line: when · km · litres (when burnt) · cost. */
@Composable
private fun eventText(e: TripLite, today: LocalDate, zone: ZoneId, is24: Boolean, currency: String): String {
    val w = rememberGrLang().words
    val yesterday = stringResource(R.string.bricks_event_yesterday)
    val locale = Locale.getDefault()
    val whenText = when (val d = eventDay(e.startMs, today, zone, is24)) {
        is EventDay.Today -> amPmText("${d.time.hours}:${d.time.minutes}", d.time.pm)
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
internal const val LINE_TEXT_FACTOR = 1.3f
internal const val MIN_LINE_SP = 9f
private const val WEEK_TEXT_SHARE = 0.18f
private const val WEEK_TEXT_MIN_DP = 12f
private const val WEEK_TEXT_MAX_DP = 24f
private const val BAR_SHARE = 0.55f
private const val STUB_DP = 3f
private const val STUB_ALPHA = 0.5f
private const val PAST_ALPHA = 0.55f
