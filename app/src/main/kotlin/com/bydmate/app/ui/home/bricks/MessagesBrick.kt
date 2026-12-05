@file:Suppress("TooManyFunctions") // the alert tile is split into many small card composables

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
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.alerts.center.AlertsStatus
import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.ui.alertValueText
import com.bydmate.app.fork.alerts.ui.sourceTitle
import com.bydmate.app.fork.alerts.ui.whenText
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
import java.time.ZoneId

/**
 * True where the editor draws a brick (the edit grid, the catalog, the settings preview): a brick there
 * neither reacts to taps nor moves on its own. The home's pages leave it false.
 */
internal val LocalBrickEditing: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/**
 * «Центр сообщений»: the active problem alerts as severity-coloured cards (an icon chip, a title, its value
 * and the time). At 1×1 a circle with the count (✓ healthy, «—» without data); a row size shows the worst
 * alert plus «+ ещё N»; the box and tall sizes a header and a rotating window of [messagesLines] cards,
 * stepping every [ROTATE_MS] when they do not all fit. A tap opens «Предупреждения». Without [LocalBrickData]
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
        Box(Modifier.fillMaxSize().clickable(enabled = tappable) { ForkNavRequest.openAlerts() }) {
            when {
                size == BrickSize.C1x1 -> TinyMessages(tone, alerts.size)
                size.shape == SizeShape.ROW -> MessagesRow(tone, alerts, rotate = !editing)
                else -> MessagesBox(instance, size, tone, alerts, rotate = !editing)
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

/** A severity's colour: critical red, warning yellow, info blue; all follow the active skin. */
@Composable
private fun severityColor(s: Severity): Color {
    val p = SkinState.palette
    return when (s) {
        Severity.CRITICAL -> p.socRed
        Severity.WARNING -> p.socYellow
        Severity.INFO -> p.accentBlue
    }
}

/** A severity's glyph: a warning triangle for warning and critical, an «i» for information. */
private fun severityIcon(s: Severity): ImageVector = when (s) {
    Severity.CRITICAL, Severity.WARNING -> Icons.Outlined.WarningAmber
    Severity.INFO -> Icons.Outlined.Info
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

/** The header (tone dot + title + «N активных»), then the healthy / no-data look or the rotating cards. */
@Composable
private fun MessagesBox(instance: BrickInstance, size: BrickSize, tone: MessagesTone, alerts: List<Alert>, rotate: Boolean) {
    val title = instance.settings.title ?: stringResource(brickTitleRes(instance.typeId))
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
        MessagesHeader(title, tone, alerts.size)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (tone) {
                MessagesTone.NO_DATA -> CenterText(stringResource(R.string.bricks_messages_no_data))
                MessagesTone.OK -> HealthyView()
                else -> AlertCards(size, alerts, rotate)
            }
        }
    }
}

/** The tone dot, the tile title and, when there are alerts, «N активных» on the right. */
@Composable
private fun MessagesHeader(title: String, tone: MessagesTone, count: Int) {
    val p = SkinState.palette
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(toneColor(tone), CircleShape))
        Spacer(Modifier.width(8.dp))
        FitText(
            text = title,
            style = brickText(p.textSecondary, FontWeight.SemiBold, 0.4.sp),
            maxSize = 28f, minSize = 18f, modifier = Modifier.weight(1f),
        )
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            FitText(
                text = stringResource(R.string.bricks_messages_active, count),
                style = brickText(p.textMuted, FontWeight.Medium),
                maxSize = 22f, minSize = 14f, modifier = Modifier,
            )
        }
    }
}

/**
 * As many alert cards as fit the height (at most [messagesLines]), in a window over [alerts] that steps
 * every [ROTATE_MS] when there are more than fit. The card height is shared so every card is the same.
 */
@Composable
private fun AlertCards(size: BrickSize, alerts: List<Alert>, rotate: Boolean) {
    val nowMs = rememberNowMs()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val count = cardCount(maxHeight.value, messagesLines(size))
        val cardDp = cardHeight(maxHeight.value, count)
        val window = rememberWindow(alerts, count, rotate)
        RotatingWindow(window) { w ->
            Column(Modifier.fillMaxWidth()) {
                w.forEachIndexed { i, a ->
                    if (i > 0) Spacer(Modifier.height(CARD_GAP_DP.dp))
                    AlertCard(a, nowMs, cardDp)
                }
            }
        }
    }
}

/** One alert card: a severity-tinted chip with its glyph, the title over its value, the time on the right. */
@Composable
private fun AlertCard(alert: Alert, nowMs: Long, cardDp: Float) {
    val p = SkinState.palette
    val sev = severityColor(alert.severity)
    val shape = RoundedCornerShape(CARD_CORNER_DP.dp)
    val chipDp = cardDp * CHIP_SHARE
    Row(
        Modifier.fillMaxWidth().height(cardDp.dp)
            .background(sev.copy(alpha = CARD_BG_ALPHA), shape)
            .border(1.dp, sev.copy(alpha = CARD_BORDER_ALPHA), shape)
            .padding(horizontal = (cardDp * CARD_HPAD_SHARE).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(chipDp.dp).background(sev.copy(alpha = CHIP_BG_ALPHA), RoundedCornerShape((chipDp * CHIP_CORNER_SHARE).dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(severityIcon(alert.severity), contentDescription = null, tint = sev, modifier = Modifier.size((chipDp * CHIP_GLYPH_SHARE).dp))
        }
        Spacer(Modifier.width((cardDp * CHIP_GAP_SHARE).dp))
        Column(Modifier.weight(1f)) {
            FitLine(sourceTitle(alert.sourceId), p.textPrimary, FontWeight.SemiBold, cardDp * TITLE_SHARE)
            FitLine(alertValueText(alert), p.textMuted, FontWeight.Medium, cardDp * VALUE_SHARE)
        }
        Spacer(Modifier.width((cardDp * TIME_GAP_SHARE).dp))
        FitText(
            text = whenText(alert.firstSeenMs, nowMs),
            style = brickText(p.textMuted, FontWeight.Medium),
            maxSize = (cardDp * TIME_SHARE) / K, minSize = minOf(cardDp * TIME_SHARE, MIN_LINE_SP) / K, modifier = Modifier,
        )
    }
}

/** A single clipped line fitted to its column width, at a font of [sp] points (shrinks, then ellipsizes). */
@Composable
private fun FitLine(text: String, color: Color, weight: FontWeight, sp: Float) = FitText(
    text = text,
    style = brickText(color, weight),
    maxSize = sp / K, minSize = minOf(sp, MIN_LINE_SP) / K, modifier = Modifier.fillMaxWidth(), lineBox = true,
)

/** A row size: the worst/rotating alert on one line with «+ ещё N», or the healthy / no-data look centred. */
@Composable
private fun MessagesRow(tone: MessagesTone, alerts: List<Alert>, rotate: Boolean) {
    Box(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)) {
        when (tone) {
            MessagesTone.NO_DATA -> CenterText(stringResource(R.string.bricks_messages_no_data))
            MessagesTone.OK -> RowHealthy()
            else -> {
                val nowMs = rememberNowMs()
                val window = rememberWindow(alerts, 1, rotate)
                RotatingWindow(window) { w ->
                    w.firstOrNull()?.let { RowCard(it, alerts.size - 1, nowMs) }
                }
            }
        }
    }
}

/** A row-size alert: a chip, «source · value» with «+ ещё N» below when there are more, the time on the right. */
@Composable
private fun RowCard(alert: Alert, more: Int, nowMs: Long) {
    val p = SkinState.palette
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
        val h = maxHeight.value
        val sev = severityColor(alert.severity)
        val chipDp = (h * ROW_CHIP_SHARE).coerceIn(ROW_CHIP_MIN_DP, ROW_CHIP_MAX_DP)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(chipDp.dp).background(sev.copy(alpha = CHIP_BG_ALPHA), RoundedCornerShape((chipDp * CHIP_CORNER_SHARE).dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(severityIcon(alert.severity), contentDescription = null, tint = sev, modifier = Modifier.size((chipDp * CHIP_GLYPH_SHARE).dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                FitLine(sourceTitle(alert.sourceId) + " · " + alertValueText(alert), p.textPrimary, FontWeight.SemiBold, h * ROW_TITLE_SHARE)
                if (more > 0) FitLine(stringResource(R.string.bricks_messages_more, more), p.textMuted, FontWeight.Medium, h * ROW_MORE_SHARE)
            }
            Spacer(Modifier.width(10.dp))
            FitText(
                text = whenText(alert.firstSeenMs, nowMs),
                style = brickText(p.textMuted, FontWeight.Medium),
                maxSize = (h * ROW_MORE_SHARE) / K, minSize = minOf(h * ROW_MORE_SHARE, MIN_LINE_SP) / K, modifier = Modifier,
            )
        }
    }
}

/** Healthy: a green ✓ ring over «Машина здорова», with «нет активных сигналов» below when there is room. */
@Composable
private fun HealthyView() {
    val p = SkinState.palette
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val d = (minOf(maxWidth.value, maxHeight.value) * HEALTHY_RING_SHARE).coerceIn(HEALTHY_RING_MIN_DP, HEALTHY_RING_MAX_DP)
        val room = maxHeight.value
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(
                Modifier.size(d.dp)
                    .background(p.socGreen.copy(alpha = HEALTHY_FILL_ALPHA), CircleShape)
                    .border(2.dp, p.socGreen, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                FitText("✓", brickText(p.socGreen, FontWeight.Bold), maxSize = (d * 0.5f) / K, minSize = minOf(d * 0.5f, MIN_STATUS_SP) / K, modifier = Modifier)
            }
            Spacer(Modifier.height(8.dp))
            FitText(stringResource(R.string.bricks_messages_ok), brickText(p.socGreen, FontWeight.SemiBold), maxSize = 26f, minSize = 14f, modifier = Modifier)
            if (room > HEALTHY_CAPTION_MIN_DP) {
                Spacer(Modifier.height(4.dp))
                FitText(stringResource(R.string.bricks_messages_ok_caption), brickText(p.textMuted, FontWeight.Normal), maxSize = 18f, minSize = 11f, modifier = Modifier)
            }
        }
    }
}

/** A row size, healthy: a green ✓ and «Машина здорова», centred. */
@Composable
private fun RowHealthy() {
    val p = SkinState.palette
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FitText("✓", brickText(p.socGreen, FontWeight.Bold), maxSize = 28f, minSize = 14f, modifier = Modifier)
            Spacer(Modifier.width(8.dp))
            FitText(stringResource(R.string.bricks_messages_ok), brickText(p.socGreen, FontWeight.SemiBold), maxSize = 26f, minSize = 14f, modifier = Modifier)
        }
    }
}

/** A single muted line centred in the area (the no-data look). */
@Composable
private fun CenterText(text: String) {
    val p = SkinState.palette
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        FitText(text, brickText(p.textMuted, FontWeight.Medium), maxSize = 28f, minSize = 14f, modifier = Modifier)
    }
}

/** The rotating window's frame: slides up as it steps, keyed on the shown keys so a settled list holds. */
@Composable
private fun RotatingWindow(window: List<Alert>, content: @Composable (List<Alert>) -> Unit) {
    AnimatedContent(
        targetState = window,
        transitionSpec = {
            (slideInVertically(tween(SLIDE_MS)) { it } + fadeIn(tween(SLIDE_MS))) togetherWith
                (slideOutVertically(tween(SLIDE_MS)) { -it } + fadeOut(tween(SLIDE_MS))) using
                SizeTransform(clip = true)
        },
        contentKey = { w -> w.map { it.key } },
        label = "messagesWindow",
    ) { w -> content(w) }
}

/** How many [CARD_MIN_DP] cards (plus gaps) fit [avail], at least one and at most [budget]. */
private fun cardCount(avail: Float, budget: Int): Int {
    if (budget <= 0) return 0
    val fit = ((avail + CARD_GAP_DP) / (CARD_MIN_DP + CARD_GAP_DP)).toInt()
    return fit.coerceIn(1, budget)
}

/** The shared card height for [count] cards in [avail]: the space split evenly, bounded by the card limits. */
private fun cardHeight(avail: Float, count: Int): Float {
    if (count <= 0) return 0f
    val raw = (avail - CARD_GAP_DP * (count - 1)) / count
    return raw.coerceIn(minOf(CARD_MIN_DP, avail), CARD_MAX_DP)
}

/** Wall time cut to the minute (via [rememberMinuteNow]) as epoch millis, for [whenText]. */
@Composable
private fun rememberNowMs(): Long {
    val minute by rememberMinuteNow()
    return remember(minute) { minute.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
}

/**
 * The cards shown now: a window of [lines] over [alerts] that, with [rotate] and more alerts than cards,
 * steps every [ROTATE_MS]. It follows the top card's key, so a list that changes keeps its place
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

/** The text of [texts] with the largest [width]; null for none. */
internal fun widestText(texts: List<String>, width: (String) -> Int): String? = texts.maxByOrNull(width)

private val IDLE: Flow<AlertsStatus> = flowOf(AlertsStatus.NoData)
private const val ROTATE_MS = 4_000L
private const val SLIDE_MS = 400
private const val CIRCLE_ALPHA = 0.22f
private const val TINY_TEXT_SHARE = 0.42f
private val TINY_PAD = 10.dp
private const val MIN_STATUS_SP = 10f
private const val CARD_GAP_DP = 7f
private const val CARD_MIN_DP = 46f
private const val CARD_MAX_DP = 74f
private const val CARD_CORNER_DP = 11f
private const val CARD_BG_ALPHA = 0.10f
private const val CARD_BORDER_ALPHA = 0.42f
private const val CARD_HPAD_SHARE = 0.16f
private const val CHIP_SHARE = 0.56f
private const val CHIP_BG_ALPHA = 0.20f
private const val CHIP_CORNER_SHARE = 0.30f
private const val CHIP_GLYPH_SHARE = 0.56f
private const val CHIP_GAP_SHARE = 0.17f
private const val TIME_GAP_SHARE = 0.12f
private const val TITLE_SHARE = 0.255f
private const val VALUE_SHARE = 0.205f
private const val TIME_SHARE = 0.195f
private const val ROW_CHIP_SHARE = 0.62f
private const val ROW_CHIP_MIN_DP = 26f
private const val ROW_CHIP_MAX_DP = 48f
private const val ROW_TITLE_SHARE = 0.30f
private const val ROW_MORE_SHARE = 0.22f
private const val HEALTHY_RING_SHARE = 0.32f
private const val HEALTHY_RING_MIN_DP = 30f
private const val HEALTHY_RING_MAX_DP = 64f
private const val HEALTHY_FILL_ALPHA = 0.12f
private const val HEALTHY_CAPTION_MIN_DP = 110f
