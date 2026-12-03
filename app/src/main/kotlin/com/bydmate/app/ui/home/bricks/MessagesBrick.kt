package com.bydmate.app.ui.home.bricks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.alerts.center.AlertsStatus
import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.ui.alertValueText
import com.bydmate.app.fork.alerts.ui.sourceTitle
import com.bydmate.app.fork.nav.ForkNavRequest
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.home.common.fs
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.MessagesTone
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.messagesLines
import com.bydmate.bricks.messagesTone
import com.bydmate.bricks.nextWindowStart
import com.bydmate.bricks.shape
import com.bydmate.bricks.sizeOf
import com.bydmate.bricks.windowStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * True where the editor draws a brick (the edit grid, the catalog, the settings preview): a brick there
 * neither reacts to taps nor moves on its own. The home's pages leave it false.
 */
internal val LocalBrickEditing: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/**
 * «Центр сообщений»: the active problem alerts, the card tinted by the worst one. At 1×1 a circle with the
 * count (✓ healthy, «—» without data); larger, the status line and [messagesLines] rows, rotating every
 * [ROTATE_MS] when they do not all fit. A tap opens Settings › «Предупреждения». Without [LocalBrickData]
 * (catalog, templates) it draws the no-data look and takes no taps; in the editor it neither rotates nor taps.
 */
@Composable
fun MessagesBrick(instance: BrickInstance) {
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val data = LocalBrickData.current
    val editing = LocalBrickEditing.current
    val flow = remember(data) { data?.alertsStatus ?: IDLE }
    val status by flow.collectAsStateWithLifecycle(AlertsStatus.Loading)
    val alerts = (status as? AlertsStatus.Ok)?.alerts.orEmpty()
    val tone = messagesTone(status is AlertsStatus.Loading, status is AlertsStatus.NoData, alerts.map { it.severity.ordinal })
    val tappable = data != null && !editing
    BrickCard {
        Box(
            Modifier.fillMaxSize()
                .background(toneColor(tone).copy(alpha = if (tone == MessagesTone.NO_DATA) 0f else TINT_ALPHA))
                .clickable(enabled = tappable) { ForkNavRequest.openAlerts() },
        ) {
            if (size == BrickSize.C1x1) {
                TinyMessages(tone, alerts.size)
            } else {
                MessagesBody(instance, size, tone, alerts, rotate = !editing)
            }
        }
    }
}

/** The tone's accent: green healthy, yellow/red by the worst alert, muted for information and no data. */
@Composable
private fun toneColor(tone: MessagesTone): Color {
    val p = SkinState.palette
    return when (tone) {
        MessagesTone.OK -> p.socGreen
        MessagesTone.WARNING -> p.socYellow
        MessagesTone.CRITICAL -> p.socRed
        MessagesTone.INFO, MessagesTone.NO_DATA -> p.textMuted
    }
}

@Composable
private fun severityColor(s: Severity): Color {
    val p = SkinState.palette
    return when (s) {
        Severity.CRITICAL -> p.socRed
        Severity.WARNING -> p.socYellow
        Severity.INFO -> p.textMuted
    }
}

/** 1×1: only a circle in the tone's colour with the count, ✓ when healthy, «—» without data; never rotates. */
@Composable
private fun TinyMessages(tone: MessagesTone, count: Int) {
    val p = SkinState.palette
    val color = toneColor(tone)
    val text = when (tone) {
        MessagesTone.NO_DATA -> "—"
        MessagesTone.OK -> "✓"
        else -> count.toString()
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(TINY_PAD), contentAlignment = Alignment.Center) {
        val d = minOf(maxWidth.value, maxHeight.value)
        Box(
            Modifier.size(d.dp)
                .background(color.copy(alpha = CIRCLE_ALPHA), CircleShape)
                .border(2.dp, color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val sp = d * TINY_TEXT_SHARE
            FitText(
                text = text,
                style = brickText(if (tone == MessagesTone.NO_DATA) p.textMuted else p.textPrimary, FontWeight.SemiBold),
                maxSize = sp / K, minSize = minOf(sp, MIN_STATUS_SP) / K, modifier = Modifier,
            )
        }
    }
}

/** The header (not in a row size), the status line, then the rotating window of alert rows. */
@Composable
private fun MessagesBody(instance: BrickInstance, size: BrickSize, tone: MessagesTone, alerts: List<Alert>, rotate: Boolean) {
    val lines = messagesLines(size)
    val window = rememberWindow(alerts, lines, rotate)
    // The row text: «source · value», as on the «Предупреждения» screen.
    val texts = alerts.associate { it.key to sourceTitle(it.sourceId) + " · " + alertValueText(it) }
    val row = size.shape == SizeShape.ROW
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = if (row) 10.dp else 14.dp)) {
        if (!row) {
            BrickHeader(instance.settings.title ?: stringResource(brickTitleRes(instance.typeId)), 0)
            Spacer(Modifier.height(6.dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val total = maxHeight.value
            val statusDp = when {
                alerts.isEmpty() -> total.coerceAtMost(STATUS_MAX_DP)
                row -> total * ROW_STATUS_SHARE
                else -> (total * STATUS_SHARE).coerceIn(STATUS_MIN_DP, STATUS_MAX_DP)
            }
            val lineDp = if (lines > 0) ((total - statusDp - GAP_DP) / lines).coerceIn(0f, LINE_MAX_DP) else 0f
            val lineStyle = brickText(SkinState.palette.textPrimary, FontWeight.Medium)
            val fitTo = rememberWidest(texts.values.toList(), lineStyle, lineDp / LINE_TEXT_FACTOR / K)
            Column(Modifier.fillMaxSize()) {
                MessagesStatus(tone, alerts.size, statusDp)
                if (alerts.isNotEmpty() && lineDp > 0f) {
                    Spacer(Modifier.height(GAP_DP.dp))
                    AnimatedContent(
                        targetState = window,
                        transitionSpec = {
                            (slideInVertically(tween(SLIDE_MS)) { it } + fadeIn(tween(SLIDE_MS))) togetherWith
                                (slideOutVertically(tween(SLIDE_MS)) { -it } + fadeOut(tween(SLIDE_MS))) using
                                SizeTransform(clip = true)
                        },
                        contentKey = { w -> w.map { it.key } },
                        label = "messagesWindow",
                    ) { w ->
                        Column(Modifier.fillMaxWidth().height((lineDp * lines).dp)) {
                            for (a in w) AlertRow(a, texts[a.key].orEmpty(), fitTo, lineStyle, lineDp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The rows shown now: a window of [lines] over [alerts] that, with [rotate] and more alerts than rows,
 * steps every [ROTATE_MS]. It follows the top row's key, so a list that changes keeps its place
 * ([windowStart] / [nextWindowStart]) and never shows an empty frame.
 */
@Composable
private fun rememberWindow(alerts: List<Alert>, lines: Int, rotate: Boolean): List<Alert> {
    val keys = alerts.map { it.key }
    var top by remember { mutableStateOf<String?>(null) }
    var lastStart by remember { mutableIntStateOf(0) }
    val start = windowStart(keys, top, lastStart, lines)
    LaunchedEffect(keys, lines) {
        lastStart = start
        top = keys.getOrNull(start)
    }
    val currentKeys by rememberUpdatedState(keys)
    val ticking = rotate && lines > 0 && alerts.size > lines
    LaunchedEffect(ticking, lines) {
        if (!ticking) return@LaunchedEffect
        while (true) {
            delay(ROTATE_MS)
            val k = currentKeys
            val next = nextWindowStart(k, top, lastStart, lines)
            lastStart = next
            top = k.getOrNull(next)
        }
    }
    return alerts.drop(start).take(lines)
}

/**
 * The widest of [texts] in [style] at [size] (FitText units): every row of a tile is fitted to it, so all rows
 * share one font size, and as it is taken over all the alerts, not the window shown, the size holds while the
 * rows rotate.
 */
@Composable
private fun rememberWidest(texts: List<String>, style: TextStyle, size: Float): AnnotatedString? {
    val measurer = rememberTextMeasurer()
    return remember(texts, style, size, measurer) {
        val sized = style.copy(fontSize = fs(size))
        widestText(texts) { t -> measurer.measure(t, sized, maxLines = 1, softWrap = false).size.width }
            ?.let { AnnotatedString(it) }
    }
}

/** The text of [texts] with the largest [width]; null for none. */
internal fun widestText(texts: List<String>, width: (String) -> Int): String? = texts.maxByOrNull(width)

/** A dot in the tone's colour and «Машина здорова» / «Сообщений: N» / «Нет данных». */
@Composable
private fun MessagesStatus(tone: MessagesTone, count: Int, heightDp: Float) {
    val p = SkinState.palette
    val text = when (tone) {
        MessagesTone.NO_DATA -> stringResource(R.string.bricks_messages_no_data)
        MessagesTone.OK -> stringResource(R.string.bricks_messages_ok)
        else -> stringResource(R.string.bricks_messages_count, count)
    }
    val sp = heightDp / STATUS_TEXT_FACTOR
    // The text box is one line tall (lineBox), so centring the row puts the dot on the line's centre.
    Row(Modifier.fillMaxWidth().height(heightDp.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(DOT_DP.dp).background(toneColor(tone), CircleShape))
        Spacer(Modifier.width(8.dp))
        FitText(
            text = text,
            style = brickText(if (tone == MessagesTone.NO_DATA) p.textMuted else p.textPrimary, FontWeight.SemiBold),
            maxSize = sp / K, minSize = minOf(sp, MIN_STATUS_SP) / K, modifier = Modifier.weight(1f), lineBox = true,
        )
    }
}

/**
 * One alert: the severity dot and [text], fitted to [fitTo] (the tile's widest row) so every row has one size.
 * The text box is one line tall, so centring the row puts the dot on the line's centre.
 */
@Composable
private fun AlertRow(alert: Alert, text: String, fitTo: AnnotatedString?, style: TextStyle, heightDp: Float) {
    val sp = heightDp / LINE_TEXT_FACTOR
    Row(Modifier.fillMaxWidth().height(heightDp.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(ROW_DOT_DP.dp).background(severityColor(alert.severity), CircleShape))
        Spacer(Modifier.width(8.dp))
        FitText(
            text = AnnotatedString(text), style = style,
            maxSize = sp / K, minSize = minOf(sp, MIN_LINE_SP) / K,
            modifier = Modifier.weight(1f), lineBox = true, fitTo = fitTo,
        )
    }
}

private val IDLE: Flow<AlertsStatus> = flowOf(AlertsStatus.NoData)
private const val ROTATE_MS = 4_000L
private const val SLIDE_MS = 400
private const val TINT_ALPHA = 0.10f
private const val CIRCLE_ALPHA = 0.22f
private const val TINY_TEXT_SHARE = 0.42f
private val TINY_PAD = 10.dp
private const val STATUS_SHARE = 0.2f
private const val ROW_STATUS_SHARE = 0.45f
private const val STATUS_MIN_DP = 22f
private const val STATUS_MAX_DP = 44f
private const val LINE_MAX_DP = 40f
private const val GAP_DP = 6f
private const val STATUS_TEXT_FACTOR = 1.4f
private const val MIN_STATUS_SP = 10f
private const val DOT_DP = 10f
private const val ROW_DOT_DP = 8f
