package com.bydmate.app.fork.tank.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.ui.settings.SettingActionRow
import com.bydmate.app.ui.settings.SettingInfoRow
import com.bydmate.app.ui.skin.AlertDialog
import com.bydmate.app.ui.skin.Text
import com.bydmate.app.ui.skin.TextButton
import com.bydmate.app.ui.theme.AccentGreen
import com.bydmate.app.ui.theme.AccentOrange
import com.bydmate.app.ui.theme.CardBorder
import com.bydmate.app.ui.theme.TextMuted
import com.bydmate.app.ui.theme.TextPrimary
import com.bydmate.app.ui.theme.TextSecondary
import com.bydmate.bricks.TankCurve
import java.util.Locale

private const val DIM_ALPHA = 0.35f

/** «Мой автомобиль» › «Кривая бака»: stats, the % → litres chart and «Сбросить». fork-local. */
@Composable
fun TankCurveBlock(vm: TankCurveViewModel = hiltViewModel()) {
    val curve by vm.curve.collectAsStateWithLifecycle()
    TankCurveContent(curve, onReset = vm::reset)
}

@Composable
private fun TankCurveContent(curve: TankCurve?, onReset: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    var confirm by remember { mutableStateOf(false) }
    val title = stringResource(R.string.tank_curve_title)
    when (val status = tankCurveStatus(curve, locale)) {
        TankCurveStatus.Collecting -> SettingInfoRow(title = title, description = stringResource(R.string.tank_curve_collecting))
        is TankCurveStatus.Ready -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val stats = pluralStringResource(R.plurals.tank_curve_stats, status.points, status.points, status.accuracy)
            SettingActionRow(
                title = title,
                description = stats,
                buttonLabel = stringResource(R.string.tank_curve_reset),
                onClick = { confirm = true },
            )
            if (curve != null) {
                TankCurveChart(curve, locale, description = "$title. $stats")
                TankCurveLegend(sparse = (0 until BINS).any { !curve.confidentAt(it * BIN_PCT) })
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.tank_curve_reset_confirm), color = TextPrimary) },
            confirmButton = {
                TextButton(onClick = { confirm = false; onReset() }) {
                    Text(stringResource(R.string.tank_curve_reset), color = AccentGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) {
                    Text(stringResource(R.string.tank_curve_cancel), color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun TankCurveChart(curve: TankCurve, locale: Locale, description: String) {
    val measurer = rememberTextMeasurer()
    val curveColor = AccentOrange
    val lineColor = TextMuted
    val axisColor = CardBorder
    val labelStyle = TextStyle(color = TextMuted, fontSize = 11.sp)
    val topLabel = stringResource(R.string.tank_curve_axis_litres, litresText(curve.tankL, locale, trimWhole = true))
    // a picture to TalkBack: it reads the block's title and stats
    Canvas(modifier = Modifier.fillMaxWidth().height(160.dp).semantics { contentDescription = description }) {
        val top = measurer.measure(topLabel, labelStyle)
        val zero = measurer.measure("0", labelStyle)
        val xLabels = listOf(0, 50, 100).map { it to measurer.measure(if (it == 100) "100 %" else "$it", labelStyle) }
        val gap = 6.dp.toPx()
        val left = maxOf(top.size.width, zero.size.width) + gap
        val plotTop = top.size.height / 2f
        val right = size.width - xLabels.last().second.size.width / 2f
        val bottom = size.height - xLabels.first().second.size.height - gap / 2
        val w = right - left
        val h = bottom - plotTop
        if (w <= 0f || h <= 0f) return@Canvas
        val o = Offset(left, plotTop)

        // axes and the 50 % tick
        drawLine(axisColor, Offset(left, bottom), Offset(right, bottom), 1.dp.toPx())
        drawLine(axisColor, Offset(left, plotTop), Offset(left, bottom), 1.dp.toPx())
        drawLine(axisColor, Offset(left + w / 2, plotTop), Offset(left + w / 2, bottom), 1.dp.toPx(), alpha = 0.5f)
        drawText(top, topLeft = Offset(left - gap - top.size.width, 0f))
        drawText(zero, topLeft = Offset(left - gap - zero.size.width, bottom - zero.size.height / 2f))
        for ((pct, t) in xLabels) {
            drawText(t, topLeft = Offset(left + xAt(pct, w) - t.size.width / 2f, bottom + gap / 2))
        }

        // the straight estimate: volume × %
        drawLine(
            lineColor, o + Offset(0f, h), o + Offset(w, 0f), 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
        )
        // the curve: a dimmed bin has fewer than 3 observations
        val segs = curveSegments(curve, w, h)
        for (s in segs) {
            drawLine(
                curveColor, o + Offset(s.x0, s.y0), o + Offset(s.x1, s.y1), 2.5.dp.toPx(),
                cap = StrokeCap.Round, alpha = if (s.confident) 1f else DIM_ALPHA,
            )
        }
        for (s in segs) edgeDot(curveColor, o + Offset(s.x1, s.y1), s.confident)
    }
}

private fun DrawScope.edgeDot(color: Color, at: Offset, filled: Boolean) {
    val r = 3.dp.toPx()
    if (filled) {
        drawCircle(color, r, at)
    } else {
        drawCircle(color, r, at, alpha = DIM_ALPHA + 0.25f, style = Stroke(1.5.dp.toPx()))
    }
}

@Composable
private fun TankCurveLegend(sparse: Boolean) {
    val curveColor = AccentOrange
    val lineColor = TextMuted
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(stringResource(R.string.tank_curve_legend_curve)) {
            drawLine(curveColor, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.5.dp.toPx())
        }
        LegendItem(stringResource(R.string.tank_curve_legend_linear)) {
            drawLine(
                lineColor, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
            )
        }
        if (sparse) {
            LegendItem(stringResource(R.string.tank_curve_legend_sparse)) {
                edgeDot(curveColor, center, filled = false)
            }
        }
    }
}

@Composable
private fun LegendItem(text: String, swatch: DrawScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(width = 18.dp, height = 10.dp), onDraw = swatch)
        Text(text, color = TextSecondary, fontSize = 12.sp)
    }
}

private fun previewCurve(points: Int): TankCurve {
    // bottom-heavy: the low bins hold more litres per %
    val bins = listOf(8.0, 7.5, 7.0, 6.5, 6.0, 5.5, 5.0, 5.0, 4.8, 4.7)
    return TankCurve(bins.sum(), bins, listOf(0, 1, 4, 6, 8, 9, 7, 5, 2, 0), 1.43, points)
}

@Preview(widthDp = 720, backgroundColor = 0xFF1A1F2B, showBackground = true)
@Composable
private fun TankCurveReadyPreview() {
    Column { TankCurveContent(previewCurve(12), onReset = {}) }
}

@Preview(widthDp = 720, backgroundColor = 0xFF1A1F2B, showBackground = true)
@Composable
private fun TankCurveCollectingPreview() {
    Column { TankCurveContent(null, onReset = {}) }
}
