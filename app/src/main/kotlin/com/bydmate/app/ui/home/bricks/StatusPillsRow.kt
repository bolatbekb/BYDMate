@file:Suppress("TooManyFunctions") // small composables: the pill, its label, value and divider, one per pill kind

package com.bydmate.app.ui.home.bricks

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.data.autoservice.Pm25
import com.bydmate.app.fork.air.AirTrackSettings
import com.bydmate.app.ui.graphite.AqiGrade
import com.bydmate.app.ui.graphite.PmSide
import com.bydmate.app.ui.graphite.aqiColor
import com.bydmate.app.ui.graphite.pm25SideValues
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.fork.bricks.SystemLoad
import com.bydmate.app.fork.bricks.SystemLoadValue
import com.bydmate.app.ui.graphite.LocalGr
import com.bydmate.app.ui.graphite.grPill
import com.bydmate.app.ui.graphite.grStyle
import com.bydmate.app.ui.home.common.TempKind
import com.bydmate.app.ui.home.common.fs
import com.bydmate.app.ui.home.common.px
import com.bydmate.app.ui.home.common.tempGradeColor
import com.bydmate.app.ui.skin.isLight
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.EnergyShow
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.StatusPill
import com.bydmate.bricks.StatusPills
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlin.math.roundToInt

/**
 * fork: the pills in the middle of the «Моя панель» status line (owner 2026-12-15), at most two, in the order
 * they were switched on: temperatures, PM2.5, the battery and the tank, the honest range, the head unit's CPU and RAM. A pill with nothing
 * to show (no PM2.5 sensor) takes no room. The car values come from the page's own subscription ([values]).
 */
@Composable
internal fun StatusPillsRow(
    graphite: Boolean,
    values: () -> Map<String, MetricValue?>,
    pm25: Flow<Pm25?>,
    isPhev: Boolean,
    modifier: Modifier = Modifier,
) {
    val pills = BricksHomeSettings.statusPills
    if (pills.isEmpty()) return
    val wantPm = StatusPill.PM25 in pills
    val pmFlow = remember(pm25, wantPm) { if (wantPm) pm25 else flowOf(null) }
    val pm by pmFlow.collectAsStateWithLifecycle(null)
    val pmSeen by AirTrackSettings.sensorSeen.collectAsStateWithLifecycle()
    val pmSides = remember(pm, pmSeen) { pm25SideValues(pm, pmSeen) }
    val v = values()
    // no PM2.5 sensor on this car: the pill takes no place, the other one stands on the middle line alone;
    // a sensor that has answered before shows «—» on a failed read
    val shown = pills.filter { it != StatusPill.PM25 || pmSides != null }
    val pill: @Composable (StatusPill) -> Unit = { p ->
        when (p) {
            StatusPill.TEMPS -> TempsPill(graphite, v)
            StatusPill.PM25 -> pmSides?.let { Pm25Pill(graphite, it) }
            StatusPill.ENERGY -> EnergyPill(graphite, v, BricksHomeSettings.energyShow, isPhev)
            StatusPill.RANGE -> Pill(graphite, R.drawable.gr_ic_route) {
                Label(stringResource(R.string.status_pill_range), graphite)
                Value(metricText(StatusPills.RANGE, v[StatusPills.RANGE]), graphite)
            }
            StatusPill.SYSTEM -> SystemPill(graphite)
        }
    }
    // The page's middle line (between cells 6 and 7) is the anchor (owner 2026-12-15): two pills meet on it, one
    // stands centred on it; the date and the mode chips on the left never move them.
    when (shown.size) {
        0 -> Unit
        1 -> Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { pill(shown[0]) }
        else -> Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(end = px(7)), contentAlignment = Alignment.CenterEnd) { pill(shown[0]) }
            Box(Modifier.weight(1f).padding(start = px(7)), contentAlignment = Alignment.CenterStart) { pill(shown[1]) }
        }
    }
}

@Composable
private fun TempsPill(graphite: Boolean, v: Map<String, MetricValue?>) {
    val light = SkinState.palette.isLight
    Pill(graphite, R.drawable.gr_ic_therm) {
        Label(stringResource(R.string.status_pill_cabin), graphite)
        Value(metricText(StatusPills.TEMP_IN, v[StatusPills.TEMP_IN]), graphite, tempColor(TempKind.CABIN, v[StatusPills.TEMP_IN], light))
        Divider(graphite)
        Label(stringResource(R.string.status_pill_outside), graphite)
        Value(metricText(StatusPills.TEMP_OUT, v[StatusPills.TEMP_OUT]), graphite, tempColor(TempKind.OUTSIDE, v[StatusPills.TEMP_OUT], light))
    }
}

@Composable
private fun Pm25Pill(graphite: Boolean, sides: List<Pair<PmSide, Int?>>) {
    val light = SkinState.palette.isLight
    Pill(graphite, R.drawable.gr_ic_fan) {
        Label("PM2.5:", graphite)
        sides.forEachIndexed { i, (side, v) ->
            if (i > 0) Divider(graphite)
            val label = if (side == PmSide.CABIN) R.string.status_pill_cabin else R.string.status_pill_outside
            Label(stringResource(label), graphite)
            Value(v?.toString() ?: "—", graphite, v?.let { aqiColor(AqiGrade.of(it), light) })
        }
    }
}

@Composable
private fun EnergyPill(graphite: Boolean, v: Map<String, MetricValue?>, show: EnergyShow, isPhev: Boolean) {
    val (batKey, tankKey) = StatusPills.energyKeys(show, isPhev)
    Pill(graphite, R.drawable.gr_ic_battery) {
        Label(stringResource(R.string.status_pill_bat), graphite)
        Value(energyText(show, batKey, v[batKey]), graphite)
        if (tankKey != null) {
            Divider(graphite)
            Icon(painterResource(R.drawable.gr_ic_fuel), null, tint = accent(graphite), modifier = Modifier.size(px(24)))
            Label(stringResource(R.string.status_pill_tank), graphite)
            Value(energyText(show, tankKey, v[tankKey]), graphite)
        }
    }
}

/** The head unit's load: «CPU 23% | RAM 61%», read only while the pill is on screen ([SystemLoad]). */
@Composable
private fun SystemPill(graphite: Boolean) {
    val context = LocalContext.current
    val flow = remember(context) { SystemLoad.flow(context) }
    val load by flow.collectAsStateWithLifecycle(SystemLoadValue(null, null))
    Pill(graphite, R.drawable.gr_ic_gauge) {
        Label("CPU", graphite)
        Value(load.cpuPercent?.let { "$it%" } ?: DASH, graphite, loadColor(load.cpuPercent))
        Divider(graphite)
        Label("RAM", graphite)
        Value(load.ramPercent?.let { "$it%" } ?: DASH, graphite, loadColor(load.ramPercent))
    }
}

/** A load past [LOAD_HIGH] % is drawn in the skin's warning colour. */
@Composable
private fun loadColor(percent: Int?): Color? = if (percent != null && percent >= LOAD_HIGH) SkinState.palette.accentOrange else null

/** The level / what is left as the tiles write it; what fits to full with «+»; to full in % as 100 − level. */
@Composable
private fun energyText(show: EnergyShow, key: String, value: MetricValue?): String = when (show) {
    EnergyShow.LEVEL, EnergyShow.REMAIN -> metricText(key, value)
    EnergyShow.TO_FULL -> metricText(key, value).let { if (it == DASH) it else "+$it" }
    EnergyShow.TO_FULL_PCT -> (value as? MetricValue.Num)?.let { "+${(100 - it.v).coerceIn(0.0, 100.0).roundToInt()}%" } ?: DASH
}

/** A pill like the mode chip: the skin's raised surface, or the Graphite chip. */
@Composable
private fun Pill(graphite: Boolean, @DrawableRes icon: Int, content: @Composable RowScope.() -> Unit) {
    val base = Modifier.height(px(56))
    val shaped = if (graphite) {
        val p = LocalGr.current
        base.grPill(p.chip, p.chipEdge, p.edgeStyle, 28f)
    } else {
        base.background(SkinState.palette.cardSurfaceElevated, RoundedCornerShape(px(28)))
    }
    Row(
        shaped.padding(start = px(18), end = px(24)),
        horizontalArrangement = Arrangement.spacedBy(px(10)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = accent(graphite), modifier = Modifier.size(px(24)))
        content()
    }
}

@Composable
private fun Label(text: String, graphite: Boolean) {
    val style = if (graphite) {
        grStyle(22f, 400, color = LocalGr.current.textSecondary)
    } else {
        brickText(SkinState.palette.textSecondary, FontWeight.Normal).copy(fontSize = fs(22f))
    }
    Text(text, maxLines = 1, softWrap = false, style = style)
}

@Composable
private fun Value(text: String, graphite: Boolean, color: Color? = null) {
    val style = if (graphite) {
        grStyle(22f, 600, color = color ?: LocalGr.current.textPrimary)
    } else {
        brickText(color ?: SkinState.palette.textPrimary, FontWeight.SemiBold).copy(fontSize = fs(22f))
    }
    Text(text, maxLines = 1, softWrap = false, style = style)
}

@Composable
private fun Divider(graphite: Boolean) {
    val c = if (graphite) LocalGr.current.textTertiary else SkinState.palette.textMuted
    Box(Modifier.padding(horizontal = px(4)).width(px(2)).height(px(26)).background(c.copy(alpha = DIVIDER_ALPHA)))
}

@Composable
private fun accent(graphite: Boolean): Color = if (graphite) LocalGr.current.electric else SkinState.palette.accentGreen

private fun tempColor(kind: TempKind, v: MetricValue?, light: Boolean): Color? =
    (v as? MetricValue.Num)?.let { tempGradeColor(kind, it.v.roundToInt(), light) }

private const val DIVIDER_ALPHA = 0.5f
private const val LOAD_HIGH = 85
