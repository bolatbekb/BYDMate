package com.bydmate.app.fork.ledger.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.fork.ledger.domain.ChartBar
import com.bydmate.app.fork.ledger.domain.CumulativePoint
import com.bydmate.app.ui.theme.AccentGreen
import com.bydmate.app.ui.theme.CardSurfaceElevated
import com.bydmate.app.ui.theme.ChartGrid
import com.bydmate.app.ui.theme.TextMuted
import com.bydmate.app.ui.theme.TextPrimary
import com.bydmate.app.ui.theme.TextSecondary
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

// Canvas charts of Settings › Expenses › Summary: monthly bars, cost per km, running total vs a petrol car.

/** Muted grey of the petrol-car line. */
internal val IceLine = Color(0xFF8A94A3)

/** A round step for the axis: 1, 2, 2.5 or 5 × 10ⁿ giving at most four gridlines. */
internal fun axisStep(max: Double): Double {
    if (max <= 0.0) return 1.0
    val p = 10.0.pow(floor(log10(max)) - 1)
    return listOf(1.0, 2.0, 2.5, 5.0, 10.0, 20.0, 25.0, 50.0, 100.0).map { it * p }.first { ceil(max / it) <= AXIS_LINES }
}

private const val AXIS_LINES = 4
private val AxisWidth = 64.dp
private val LabelHeight = 20.dp

@Composable
internal fun BarsChart(bars: List<ChartBar>, selected: Int?, colors: List<Color>, fmt: LedgerFmt, onTap: (Int) -> Unit) {
    val tm = rememberTextMeasurer()
    val axisStyle = TextStyle(color = TextMuted, fontSize = 11.sp)
    val labelStyle = TextStyle(color = TextSecondary, fontSize = 11.sp)
    val strongStyle = labelStyle.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
    val grid = ChartGrid
    val anyCurrent = bars.any { it.current }
    Canvas(
        Modifier.fillMaxWidth().height(200.dp).pointerInput(bars) {
            detectTapGestures { pos ->
                val left = AxisWidth.toPx()
                val slot = (size.width - left) / bars.size
                val i = ((pos.x - left) / slot).toInt()
                if (pos.x >= left && i in bars.indices) onTap(i)
            }
        },
    ) {
        val left = AxisWidth.toPx()
        val bottom = size.height - LabelHeight.toPx()
        val max = bars.maxOf { it.total }.coerceAtLeast(1.0)
        val step = axisStep(max)
        val top = ceil(max / step) * step
        fun y(v: Double) = (bottom - bottom * (v / top)).toFloat()
        axis(top, step, left, ::y, AxisInk(grid, tm, axisStyle, fmt))
        val slot = (size.width - left) / bars.size
        val w = (slot * 0.58f).coerceAtMost(44.dp.toPx())
        val gap = 2.dp.toPx()
        bars.forEachIndexed { i, b ->
            val x = left + slot * i + (slot - w) / 2
            val focus = when {
                selected != null -> i == selected
                anyCurrent -> b.current
                else -> true
            }
            val alpha = if (focus) 1f else 0.35f
            var base = bottom
            val parts = listOf(b.electricity to colors[0], b.fuel to colors[1], b.other to colors[2]).filter { it.first > 0.0 }
            parts.forEachIndexed { k, (v, c) ->
                val hgt = bottom - y(v)
                val segTop = base - hgt
                val isTop = k == parts.lastIndex
                val drawH = (hgt - if (isTop) 0f else gap).coerceAtLeast(0f)
                if (isTop && drawH > 4.dp.toPx()) {
                    val r = CornerRadius(4.dp.toPx())
                    val rect = RoundRect(x, segTop, x + w, segTop + drawH, r, r, CornerRadius.Zero, CornerRadius.Zero)
                    drawPath(Path().apply { addRoundRect(rect) }, c.copy(alpha = alpha))
                } else {
                    drawRect(c.copy(alpha = alpha), Offset(x, segTop + if (isTop) 0f else gap), Size(w, drawH))
                }
                base = segTop
            }
            val label = b.month?.let(fmt::shortMonth) ?: b.year.toString()
            val bold = selected == i || (selected == null && b.current)
            val lay = tm.measure(label, if (bold) strongStyle else labelStyle)
            if (bars.size <= MAX_LABELS || i % 2 == 0 || bold) {
                drawText(lay, topLeft = Offset(left + slot * i + (slot - lay.size.width) / 2, bottom + 4.dp.toPx()))
            }
        }
    }
}

private const val MAX_LABELS = 14

/** What the y-axis is drawn with. */
private class AxisInk(val grid: Color, val tm: TextMeasurer, val style: TextStyle, val fmt: LedgerFmt)

private fun DrawScope.axis(top: Double, step: Double, left: Float, y: (Double) -> Float, ink: AxisInk) {
    var v = 0.0
    while (v <= top + step / 2) {
        val yy = y(v)
        drawLine(ink.grid, Offset(left, yy), Offset(size.width, yy), 1.dp.toPx())
        val lay = ink.tm.measure(ink.fmt.whole(v), ink.style)
        drawText(lay, topLeft = Offset(left - 8.dp.toPx() - lay.size.width, yy - lay.size.height / 2))
        v += step
    }
}

@Composable
internal fun PerKmChart(bars: List<ChartBar>, selected: Int?, fmt: LedgerFmt) {
    val tm = rememberTextMeasurer()
    val axisStyle = TextStyle(color = TextMuted, fontSize = 11.sp)
    val valueStyle = TextStyle(color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    val labelStyle = TextStyle(color = TextSecondary, fontSize = 11.sp)
    val grid = ChartGrid
    val line = AccentGreen
    val ring = CardSurfaceElevated
    Canvas(Modifier.fillMaxWidth().height(150.dp)) {
        val left = AxisWidth.toPx()
        val bottom = size.height - LabelHeight.toPx()
        val vals = bars.map { it.costPerKm }
        val max = vals.filterNotNull().maxOrNull()?.times(1.15) ?: return@Canvas
        val step = axisStep(max)
        val top = ceil(max / step) * step
        fun y(v: Double) = (bottom - (bottom - 8.dp.toPx()) * (v / top)).toFloat()
        axis(top, step, left, ::y, AxisInk(grid, tm, axisStyle, fmt))
        val slot = (size.width - left) / bars.size
        fun x(i: Int) = left + slot * i + slot / 2
        var path: Path? = null
        vals.forEachIndexed { i, v ->
            if (v == null) { path?.let { drawPath(it, line, style = Stroke(2.dp.toPx())) }; path = null; return@forEachIndexed }
            path = (path ?: Path().also { it.moveTo(x(i), y(v)) }).also { it.lineTo(x(i), y(v)) }
        }
        path?.let { drawPath(it, line, style = Stroke(2.dp.toPx())) }
        vals.forEachIndexed { i, v ->
            if (v == null) return@forEachIndexed
            val r = if (i == selected) 6.dp.toPx() else 4.dp.toPx()
            drawCircle(ring, r + 2.dp.toPx(), Offset(x(i), y(v)))
            drawCircle(line, r, Offset(x(i), y(v)))
        }
        bars.forEachIndexed { i, b ->
            if (bars.size <= MAX_LABELS || i % 2 == 0 || i == selected) {
                val lay = tm.measure(b.month?.let(fmt::shortMonth) ?: b.year.toString(), labelStyle)
                drawText(lay, topLeft = Offset(x(i) - lay.size.width / 2f, bottom + 4.dp.toPx()))
            }
        }
        val shown = selected?.takeIf { vals.getOrNull(it) != null } ?: vals.indexOfLast { it != null }
        vals.getOrNull(shown)?.let { v ->
            val lay = tm.measure(fmt.one(v), valueStyle)
            val lx = (x(shown) - lay.size.width / 2).coerceIn(left, size.width - lay.size.width)
            drawText(lay, topLeft = Offset(lx, (y(v) - lay.size.height - 6.dp.toPx()).coerceAtLeast(0f)))
        }
    }
}

@Composable
internal fun CumulativeChart(points: List<CumulativePoint>, fmt: LedgerFmt) {
    val tm = rememberTextMeasurer()
    val axisStyle = TextStyle(color = TextMuted, fontSize = 11.sp)
    val labelStyle = TextStyle(color = TextSecondary, fontSize = 11.sp)
    val endStyle = TextStyle(color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    val grid = ChartGrid
    val ours = AccentGreen
    Canvas(Modifier.fillMaxWidth().height(220.dp)) {
        val left = AxisWidth.toPx()
        val right = size.width - 8.dp.toPx()
        val bottom = size.height - LabelHeight.toPx()
        val max = points.maxOf { maxOf(it.ice, it.ours) }.coerceAtLeast(1.0)
        val step = axisStep(max)
        val top = ceil(max / step) * step
        fun y(v: Double) = (bottom - (bottom - 6.dp.toPx()) * (v / top)).toFloat()
        axis(top, step, left, ::y, AxisInk(grid, tm, axisStyle, fmt))
        // the curve starts at zero before the first month
        val n = points.size
        fun x(i: Int) = left + (right - left) * i / n
        val oursPath = Path().apply { moveTo(x(0), y(0.0)); points.forEachIndexed { i, p -> lineTo(x(i + 1), y(p.ours)) } }
        val icePath = Path().apply { moveTo(x(0), y(0.0)); points.forEachIndexed { i, p -> lineTo(x(i + 1), y(p.ice)) } }
        val band = Path().apply {
            moveTo(x(0), y(0.0))
            points.forEachIndexed { i, p -> lineTo(x(i + 1), y(p.ice)) }
            for (i in n - 1 downTo 0) lineTo(x(i + 1), y(points[i].ours))
            close()
        }
        drawPath(band, ours.copy(alpha = 0.10f))
        drawPath(icePath, IceLine, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
        drawPath(oursPath, ours, style = Stroke(2.5.dp.toPx()))
        points.forEachIndexed { i, p ->
            drawCircle(ours, 3.5.dp.toPx(), Offset(x(i + 1), y(p.ours)))
            if (n <= MAX_LABELS || i % 2 == 1 || i == n - 1) {
                val lay = tm.measure(fmt.shortMonth(p.month), labelStyle)
                drawText(lay, topLeft = Offset((x(i + 1) - lay.size.width / 2f).coerceAtMost(right - lay.size.width), bottom + 4.dp.toPx()))
            }
        }
        val last = points.last()
        val iceLay = tm.measure(fmt.whole(last.ice), endStyle.copy(color = TextSecondary))
        drawText(iceLay, topLeft = Offset(right - iceLay.size.width, (y(last.ice) - iceLay.size.height - 4.dp.toPx()).coerceAtLeast(0f)))
        val oursLay = tm.measure(fmt.whole(last.ours), endStyle)
        drawText(oursLay, topLeft = Offset(right - oursLay.size.width, y(last.ours) + 6.dp.toPx()))
    }
}
