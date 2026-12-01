package com.bydmate.app.ui.home.bricks

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.ui.alertValueText
import com.bydmate.app.fork.alerts.ui.sourceTitle
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.BrickTypeSpec
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.healthProblems
import com.bydmate.bricks.healthShow
import com.bydmate.bricks.sizeOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * The status line's text for [problems] ([healthProblems]): «Всё в порядке» only for a known 0, which needs
 * the module-error scan; unknown is «Нет данных», never «all fine».
 */
@StringRes
internal fun healthStatusRes(problems: Int?): Int = when {
    problems == null -> R.string.bricks_health_unknown
    problems == 0 -> R.string.bricks_health_ok
    else -> R.string.bricks_health_problems
}

/**
 * «Здоровье» (Ruling 13): at 1×1..3×1 the standard group; larger, the status line, [healthShow]'s cells and
 * the active alerts, most important first. The alerts are collected only by a size that lists them.
 */
@Composable
fun HealthBrick(instance: BrickInstance, spec: BrickTypeSpec, values: Map<String, MetricValue?>) {
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val show = healthShow(size)
    if (show == null) {
        BrickCard { GroupBody(instance, spec, values) }
        return
    }
    val data = LocalBrickData.current
    val alertsFlow = remember(data, show.lines) { if (show.lines > 0 && data != null) data.alerts else NO_ALERTS }
    val alerts by alertsFlow.collectAsStateWithLifecycle(emptyList())
    val problems = healthProblems(values)
    PanelFrame(
        instance, spec, values, show,
        status = { h -> HealthStatus(problems, h) },
        belowGap = PANEL_GAP,
    ) { split ->
        if (show.lines <= 0) return@PanelFrame
        val p = SkinState.palette
        Spacer(Modifier.height(PANEL_GAP))
        val list = alerts.take(show.lines)
        if (list.isEmpty()) PanelLine(stringResource(R.string.bricks_health_no_alerts), p.textMuted, split.line)
        for (a in list) {
            val color = when (a.severity) {
                Severity.CRITICAL -> p.socRed
                Severity.WARNING -> p.socYellow
                Severity.INFO -> p.textMuted
            }
            PanelLine(sourceTitle(a.sourceId) + " · " + alertValueText(a), color, split.line)
        }
    }
}

/** A dot and the status: green for all fine, yellow with problems, muted without data. */
@Composable
private fun HealthStatus(problems: Int?, heightDp: Float) {
    val p = SkinState.palette
    val color = when {
        problems == null -> p.textMuted
        problems == 0 -> p.socGreen
        else -> p.socYellow
    }
    val res = healthStatusRes(problems)
    val text = if (problems != null && problems > 0) stringResource(res, problems) else stringResource(res)
    val sp = heightDp / STATUS_TEXT_FACTOR
    Row(Modifier.fillMaxWidth().height(heightDp.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(DOT_DP.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
        FitText(
            text = text,
            style = brickText(if (problems == null) p.textMuted else p.textPrimary, FontWeight.SemiBold),
            maxSize = sp / K, minSize = minOf(sp, MIN_STATUS_SP) / K, modifier = Modifier.weight(1f),
        )
    }
}

private val NO_ALERTS: Flow<List<Alert>> = flowOf(emptyList())
private const val STATUS_TEXT_FACTOR = 1.4f
private const val MIN_STATUS_SP = 10f
private const val DOT_DP = 8f
