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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.text.font.FontWeight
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
                            for (a in w) AlertRow(a, lineDp)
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
    Row(Modifier.fillMaxWidth().height(heightDp.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(DOT_DP.dp).background(toneColor(tone), CircleShape))
        Spacer(Modifier.width(8.dp))
        FitText(
            text = text,
            style = brickText(if (tone == MessagesTone.NO_DATA) p.textMuted else p.textPrimary, FontWeight.SemiBold),
            maxSize = sp / K, minSize = minOf(sp, MIN_STATUS_SP) / K, modifier = Modifier.weight(1f),
        )
    }
}

/** One alert: the severity dot and «source · value», as on the «Предупреждения» screen. */
@Composable
private fun AlertRow(alert: Alert, heightDp: Float) {
    val p = SkinState.palette
    val sp = heightDp / LINE_TEXT_FACTOR
    Row(Modifier.fillMaxWidth().height(heightDp.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(ROW_DOT_DP.dp).background(severityColor(alert.severity), CircleShape))
        Spacer(Modifier.width(8.dp))
        FitText(
            text = sourceTitle(alert.sourceId) + " · " + alertValueText(alert),
            style = brickText(p.textPrimary, FontWeight.Medium),
            maxSize = sp / K, minSize = minOf(sp, MIN_LINE_SP) / K,
            modifier = Modifier.weight(1f).fillMaxHeight(),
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
