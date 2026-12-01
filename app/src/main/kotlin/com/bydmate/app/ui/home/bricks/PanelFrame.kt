@file:Suppress("TooManyFunctions", "MatchingDeclarationName") // the shared frame of the panel bricks and its small parts; PanelSplit is only one of them

package com.bydmate.app.ui.home.bricks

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.BrickTypeSpec
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.PanelShow
import com.bydmate.bricks.enabledKeys
import com.bydmate.bricks.groupView
import com.bydmate.bricks.isGraphView
import com.bydmate.bricks.sizeOf

/** The heights (dp) of a panel's parts: the status line, the metric cells, the week strip and one text line. */
internal class PanelSplit(val status: Float, val cells: Float, val week: Float, val line: Float)

/** [gapDp] is a spacer the caller puts before the lines (the health panel's); it is taken off the cells. */
internal fun panelSplit(totalDp: Float, status: Boolean, week: Boolean, lines: Int, gapDp: Float = 0f): PanelSplit {
    val line = if (lines > 0) (totalDp * LINE_SHARE).coerceIn(LINE_MIN_DP, LINE_MAX_DP) else 0f
    val st = if (status) (totalDp * STATUS_SHARE).coerceIn(STATUS_MIN_DP, STATUS_MAX_DP) else 0f
    val wk = if (week) totalDp * WEEK_SHARE else 0f
    return PanelSplit(st, (totalDp - st - wk - line * lines - if (lines > 0) gapDp else 0f).coerceAtLeast(0f), wk, line)
}

/**
 * The frame of the panel bricks: the card, the header (title, «+N» for the enabled metrics that do not
 * fit), an optional [status] line, then [PanelShow.cells] metric cells (the hero first, larger), then
 * [below] (the week strip, the lines; [belowGap] is the spacer it starts with). The cells stand in one row when each gets ≥ [ROW_CELL_MIN_DP],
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
    belowGap: Dp = 0.dp,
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
                val split = panelSplit(maxHeight.value, status != null, show.week, show.lines, belowGap.value)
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
            for (key in keys.drop(1)) cell(key, false, (smallH - PANEL_GAP.value).coerceAtLeast(0f), Modifier.weight(1f).fillMaxHeight())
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

private const val LINE_SHARE = 0.075f
private const val LINE_MIN_DP = 18f
private const val LINE_MAX_DP = 30f
private const val STATUS_SHARE = 0.16f
private const val STATUS_MIN_DP = 22f
private const val STATUS_MAX_DP = 40f
private const val WEEK_SHARE = 0.30f

/** The hero's share of the cells' height when it sits over the others; its width weight in one row. */
private const val HERO_SHARE = 0.58f
private const val HERO_WEIGHT = 1.4f

/** Least width (dp) per cell for all cells to stand in one row. */
private const val ROW_CELL_MIN_DP = 120f
internal val PANEL_GAP = 6.dp
private val COL_GAP = 16.dp
