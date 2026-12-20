package com.bydmate.app.ui.home.bricks.custom.phev

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.graphite.FitText
import com.bydmate.app.ui.home.bricks.BrickCard
import com.bydmate.app.ui.home.bricks.custom.cluster.CLUSTER_DASH
import com.bydmate.app.ui.home.bricks.custom.cluster.clusterInt
import com.bydmate.app.ui.home.bricks.custom.cluster.clusterNum
import com.bydmate.app.ui.home.bricks.custom.cluster.numberFamily
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.MetricValue
import java.util.Locale

/**
 * The PHEV tile (owner 2026-12-20, variant 3): the honest range forecast of BYDMate next to the car's own figure,
 * in up to three rows — the total on top as a headline, then the pack (EV) and the tank, each «forecast · car». The
 * same number source and pairing as the cluster's range block ([com.bydmate.app.ui.home.bricks.custom.cluster]); a
 * standalone tile here, responsive: a short tile shows the total alone, a taller one adds the pack and the tank.
 * The parts are fixed (no picker); fork-owned, phev-only.
 */
@Composable
internal fun PhevRangeBrick(values: Map<String, MetricValue?>) {
    val p = SkinState.palette
    BrickCard {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
            val showRows = maxHeight >= ROWS_MIN_HEIGHT
            val showTitle = maxHeight >= TITLE_MIN_HEIGHT
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (showTitle) {
                    FitText(
                        stringResource(R.string.bricks_cluster_range).uppercase(Locale.getDefault()),
                        TextStyle(color = p.textMuted, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
                        maxSize = 12f, minSize = 9f, modifier = Modifier.fillMaxWidth(), lineBox = true,
                    )
                }
                TotalLine(values, p.textPrimary, p.textSecondary, Modifier.fillMaxWidth())
                if (showRows) {
                    PairLine(values, stringResource(R.string.bricks_cluster_pack), p.accentTeal, "range.realEv", "range.car", Modifier.fillMaxWidth().padding(top = 2.dp))
                    PairLine(values, stringResource(R.string.bricks_cluster_tank), p.accentOrange, "range.realFuel", "range.fuel", Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** The total: the forecast as the headline number, the car's figure after it. */
@Composable
private fun TotalLine(values: Map<String, MetricValue?>, number: Color, tail: Color, modifier: Modifier) {
    val km = stringResource(R.string.bricks_unit_km)
    val ours = clusterNum(values, "range.real")
    val car = clusterNum(values, "range.total")
    val line = buildAnnotatedString {
        withStyle(SpanStyle(fontSize = 34.sp, fontWeight = FontWeight.Light, color = number, fontFamily = numberFamily())) {
            append(clusterInt(ours ?: car))
        }
        withStyle(SpanStyle(fontSize = 13.sp, color = tail)) { append("  " + rangeTail(ours, car, km)) }
    }
    FitText(line, TextStyle(color = number), maxSize = 34f, minSize = 15f, modifier = modifier, lineBox = true)
}

/** One part row: its label in its colour, the forecast number, the car's figure after it. */
@Composable
private fun PairLine(values: Map<String, MetricValue?>, label: String, color: Color, oursKey: String, carKey: String, modifier: Modifier) {
    val p = SkinState.palette
    val km = stringResource(R.string.bricks_unit_km)
    val ours = clusterNum(values, oursKey)
    val car = clusterNum(values, carKey)
    val line = buildAnnotatedString {
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)) {
            append(label.uppercase(Locale.getDefault()))
        }
        withStyle(SpanStyle(color = p.textPrimary, fontFamily = numberFamily())) { append("  " + clusterInt(ours ?: car)) }
        withStyle(SpanStyle(color = p.textSecondary)) { append(" " + rangeTail(ours, car, km)) }
    }
    FitText(line, TextStyle(color = p.textPrimary), maxSize = 15f, minSize = 10f, modifier = modifier, lineBox = true)
}

/** After the forecast km: «км · машина 772» when the car's figure is known too, else «км»; «—» when nothing is. */
@Composable
private fun rangeTail(ours: Double?, car: Double?, km: String): String = when {
    ours == null && car == null -> CLUSTER_DASH
    ours != null && car != null -> stringResource(R.string.bricks_cluster_range_car, km, clusterInt(car))
    else -> km
}

private val TITLE_MIN_HEIGHT = 70.dp
private val ROWS_MIN_HEIGHT = 112.dp
