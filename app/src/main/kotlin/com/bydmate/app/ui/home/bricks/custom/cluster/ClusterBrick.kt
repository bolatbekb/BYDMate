@file:Suppress("TooManyFunctions") // the brick, its corners' parts and the cluster's text styles

package com.bydmate.app.ui.home.bricks.custom.cluster

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.data.vehicle.DriveMode
import com.bydmate.app.fork.DriveModeSupport
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.home.bricks.BrickCard
import com.bydmate.app.ui.home.bricks.LocalBrickEditing
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.metricText
import com.bydmate.app.ui.home.bricks.terrainIcon
import com.bydmate.app.ui.home.bricks.terrainName
import com.bydmate.app.ui.skin.family
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.tempText
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.Locale

/**
 * «Кластер» (owner's mockup 2026-12-06, «Лента»; reworked 2026-12-07): the whole page is the three dials
 * ([ClusterDials]) — the engine's over the two motors' rings — as large as the page lets them, with the rest laid
 * over their empty top corners and above the engine: on the left our range forecast and the car's, under it each
 * of the pack's and the tank's; in the middle the energy mode (EV / HEV), two short badges, the charge and the tank
 * with what still fits, and the off-road mode while one is on; on
 * the right the air, the pack's health and the weather ([ClusterWeather]). While editing (and in the catalog)
 * nothing moves.
 */
@Composable
internal fun ClusterBrick(values: Map<String, MetricValue?>) {
    val animate = !LocalBrickEditing.current
    BrickCard {
        Box(Modifier.fillMaxSize().padding(horizontal = EDGE_H, vertical = EDGE_V)) {
            ClusterDials(values, animate, Modifier.fillMaxSize().padding(top = DIALS_TOP))
            RangeBlock(values, Modifier.align(Alignment.TopStart).fillMaxWidth(SIDE_SHARE))
            Badges(values, Modifier.align(Alignment.TopCenter))
            Column(Modifier.align(Alignment.TopEnd).fillMaxWidth(SIDE_SHARE), horizontalAlignment = Alignment.End) {
                AirBlock(values)
                ClusterWeather(Modifier.padding(top = WEATHER_TOP))
            }
        }
    }
}

/**
 * «запас хода · прогноз», our total with the car's after it (the car's alone when ours is not known); under it,
 * small, the same for the pack and for the tank, each with its label in its colour.
 */
@Composable
private fun RangeBlock(values: Map<String, MetricValue?>, modifier: Modifier) {
    val p = SkinState.palette
    val km = stringResource(R.string.bricks_unit_km)
    val ours = clusterNum(values, "range.real")
    val car = clusterNum(values, "range.total")
    Column(modifier) {
        Text(
            stringResource(R.string.bricks_cluster_range).uppercase(Locale.getDefault()), maxLines = 1, softWrap = false,
            overflow = TextOverflow.Ellipsis, style = clusterLabel(p.textMuted),
        )
        val line = buildAnnotatedString {
            withStyle(SpanStyle(fontSize = 44.sp, fontWeight = FontWeight.Light, color = p.textPrimary, fontFamily = numberFamily())) {
                append(clusterInt(ours ?: car))
            }
            withStyle(SpanStyle(fontSize = 14.sp, color = p.textSecondary)) { append("  " + rangeTail(ours, car, km)) }
        }
        Text(line, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = clusterWords(p.textPrimary))
        val parts = listOf(
            Triple(stringResource(R.string.bricks_cluster_pack), p.accentTeal, "range.realEv" to "range.car"),
            Triple(stringResource(R.string.bricks_cluster_tank), p.accentOrange, "range.realFuel" to "range.fuel"),
        )
        for ((label, color, keys) in parts) {
            val o = clusterNum(values, keys.first)
            val c = clusterNum(values, keys.second)
            if (o == null && c == null) continue
            val part = buildAnnotatedString {
                withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)) {
                    append(label.uppercase(Locale.getDefault()))
                }
                withStyle(SpanStyle(color = p.textPrimary, fontFamily = numberFamily())) { append("  " + clusterInt(o ?: c)) }
                withStyle(SpanStyle(color = p.textSecondary)) { append(" " + rangeTail(o, c, km)) }
            }
            Text(
                part, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                style = clusterWords(p.textPrimary).copy(fontSize = 12.5.sp), modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** After our km: «км · машина 772» with both forecasts, else «км». */
@Composable
private fun rangeTail(ours: Double?, car: Double?, km: String): String =
    if (ours != null && car != null) stringResource(R.string.bricks_cluster_range_car, km, clusterInt(car)) else km

/**
 * The top line: the energy mode, EV or HEV (owner 2026-12-08), the two short badges (owner 2026-12-07)
 * «ВВБ 59 % (+18,4 кВт·ч)» and «БАК 49 % (≈+26 л)», then the off-road mode while one is on («СНЕГ», «ГОРЫ»…).
 */
@Composable
private fun Badges(values: Map<String, MetricValue?>, modifier: Modifier) {
    val p = SkinState.palette
    val terrain = rememberTerrainMode()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(BADGE_GAP), verticalAlignment = Alignment.CenterVertically) {
        (values["phev.mode"] as? MetricValue.Code)?.let { m ->
            val text = metricText("phev.mode", m)
            if (text != CLUSTER_DASH) ModePill(text, if (m.v == HEV_CODE) p.accentOrange else p.accentTeal)
        }
        Badge(
            stringResource(R.string.bricks_cluster_pack), p.accentTeal, clusterNum(values, "bat.soc"),
            values["bat.toFull"]?.let { clusterToFull(metricText("bat.toFull", it)) },
        )
        Badge(
            stringResource(R.string.bricks_cluster_tank), p.accentOrange, clusterNum(values, "phev.fuel"),
            values["phev.fuelToFull"]?.let { clusterToFull(metricText("phev.fuelToFull", it)) },
        )
        terrain?.let { ModePill(stringResource(terrainName(it)), p.accentGreen, terrainIcon(it)) }
    }
}

/** The off-road mode while the car holds one (the same source as the page's status line), else null. */
@Composable
private fun rememberTerrainMode(): DriveMode? {
    val flow = remember { TrackingService.lastData.map { DriveModeSupport.current(it) }.distinctUntilChanged() }
    val mode by flow.collectAsStateWithLifecycle(remember { DriveModeSupport.current(TrackingService.lastData.value) })
    return mode?.takeIf { it.terrain }
}

/** A mode in a pill of [color]'s tint, with its [icon] when it has one. */
@Composable
private fun ModePill(text: String, color: Color, @DrawableRes icon: Int? = null) {
    val shape = RoundedCornerShape(percent = 50)
    Row(
        Modifier.clip(shape).background(color.copy(alpha = BADGE_FILL_ALPHA)).border(1.dp, color.copy(alpha = BADGE_LINE_ALPHA), shape)
            .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text.uppercase(Locale.getDefault()), maxLines = 1, softWrap = false, style = clusterNumber(color, 17.sp, FontWeight.Medium))
    }
}

/** A pill in [color]'s tint: the label in [color], then [clusterBadge]. */
@Composable
private fun Badge(label: String, color: Color, pct: Double?, toFull: String?) {
    val p = SkinState.palette
    val shape = RoundedCornerShape(percent = 50)
    Row(
        Modifier.clip(shape).background(color.copy(alpha = BADGE_FILL_ALPHA)).border(1.dp, color.copy(alpha = BADGE_LINE_ALPHA), shape)
            .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label.uppercase(Locale.getDefault()), maxLines = 1, softWrap = false, style = clusterLabel(color).copy(fontSize = 12.sp))
        Spacer(Modifier.width(10.dp))
        Text(clusterBadge(pct, toFull), maxLines = 1, softWrap = false, style = clusterNumber(p.textPrimary, 17.sp, FontWeight.Medium))
    }
}

/** The air outside and in the cabin and the pack's temperature, then «SOH … · 12 В …». */
@Composable
private fun AirBlock(values: Map<String, MetricValue?>) {
    val p = SkinState.palette
    val temps = listOf(
        Triple("climate.outside", clusterNum(values, "climate.outside"), stringResource(R.string.bricks_cluster_outside)),
        Triple("climate.inside", clusterNum(values, "climate.inside"), stringResource(R.string.bricks_cluster_inside)),
        Triple("bat.temp", clusterPackTemp(values["bat.temp"]), stringResource(R.string.bricks_cluster_pack)),
    )
    val soh = clusterNum(values, "bat.soh")
    val v12 = clusterNum(values, "health.v12")
    Row(horizontalArrangement = Arrangement.spacedBy(AIR_GAP)) {
        for ((key, c, name) in temps) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    c?.let(::tempText) ?: CLUSTER_DASH, maxLines = 1, softWrap = false,
                    style = clusterNumber(clusterTempColor(key, c) ?: p.textPrimary, 28.sp, FontWeight.Light),
                )
                Text(
                    name.uppercase(Locale.getDefault()), maxLines = 1, softWrap = false,
                    style = clusterLabel(p.textMuted).copy(fontSize = 9.5.sp),
                )
            }
        }
    }
    if (soh != null || v12 != null) {
        val line = stringResource(
            R.string.bricks_cluster_health_line,
            soh?.let { String.format(Locale.getDefault(), "%.0f %%", it) } ?: CLUSTER_DASH,
            v12?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: CLUSTER_DASH,
        )
        Text(
            line, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
            style = clusterWords(p.textSecondary).copy(fontSize = 13.sp), modifier = Modifier.padding(top = 6.dp),
        )
    }
}

// ---- the cluster's type ----

/** A small caps label: «ПОГОДА», «ВВБ». */
@Composable
internal fun clusterLabel(color: Color): TextStyle = TextStyle(
    color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp,
    fontFamily = LocalBrickSkin.current.text.family(),
)

/** Words in the skin's text font. */
@Composable
internal fun clusterWords(color: Color): TextStyle = TextStyle(
    color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = LocalBrickSkin.current.text.family(),
)

/** A number in the skin's numeric font (the text font when it has none). */
@Composable
internal fun clusterNumber(color: Color, size: TextUnit, weight: FontWeight): TextStyle =
    TextStyle(color = color, fontSize = size, fontWeight = weight, fontFamily = numberFamily())

@Composable
internal fun numberFamily() = LocalBrickSkin.current.let { (it.numeric ?: it.text).family() }

private val EDGE_H = 24.dp
private val EDGE_V = 14.dp

/** The dials start under the badges; the side blocks lie over the dials' empty top corners. */
private val DIALS_TOP = 40.dp
private const val SIDE_SHARE = 0.27f
private val WEATHER_TOP = 10.dp
private val AIR_GAP = 18.dp
private val BADGE_GAP = 14.dp
private const val BADGE_FILL_ALPHA = 0.08f
private const val BADGE_LINE_ALPHA = 0.35f
internal const val OFF_ALPHA = 0.06f

/** «phev.mode» code of the HEV mode (1 and 2 are EV). */
private const val HEV_CODE = 3
