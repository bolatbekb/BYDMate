@file:Suppress("TooManyFunctions") // small composables: date, the drive-mode chips and the alerts badge

package com.bydmate.app.ui.home.bricks

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.app.R
import com.bydmate.app.data.autoservice.Pm25
import com.bydmate.bricks.MetricValue
import com.bydmate.app.data.vehicle.DriveMode
import com.bydmate.app.fork.DriveModeSupport
import com.bydmate.app.fork.alerts.center.AlertsStatus
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.fork.bricks.statusModes
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.home.common.fs
import com.bydmate.app.ui.home.common.px
import com.bydmate.app.ui.graphite.AlertsBadge
import com.bydmate.app.ui.graphite.Chip
import com.bydmate.app.ui.graphite.GrIcon
import com.bydmate.app.ui.graphite.LocalGr
import com.bydmate.app.ui.graphite.grDate
import com.bydmate.app.ui.graphite.grStyle
import com.bydmate.app.ui.graphite.rememberGrLang
import com.bydmate.app.ui.theme.SkinState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private const val DATE_TICK_MS = 60_000L

/** Height of the status line: the Graphite home's top bar. */
internal val STATUS_HEIGHT = px(68)

/**
 * The «Конструктор» home's status line: the date, the everyday drive mode (ECO / NORMAL / SPORT) and the
 * off-road mode, each when switched on in Settings. With the «Graphite» skin it is the Graphite home's top
 * bar (its chips, scheme and font); with any other skin, pills in the skin's colours. A mode the car does not
 * report shows nothing; the line keeps its height, so the bricks do not jump when a mode appears.
 *
 * Right after the date a badge counts the active problem alerts, coloured by the worst severity; it taps
 * through to Settings › «Предупреждения», and is hidden entirely while nothing needs attention. It is the
 * shared [com.bydmate.app.ui.graphite.AlertsBadge], the same badge the Graphite top bar shows.
 */
@Composable
internal fun BricksStatusBar(
    graphite: Boolean,
    modifier: Modifier = Modifier,
    alerts: Flow<AlertsStatus> = flowOf(AlertsStatus.Loading),
    pills: () -> Map<String, MetricValue?> = { emptyMap() },
    pm25: Flow<Pm25?> = flowOf(null),
    isPhev: Boolean = false,
) {
    val modeFlow = remember { TrackingService.lastData.map { DriveModeSupport.current(it) }.distinctUntilChanged() }
    val mode by modeFlow.collectAsStateWithLifecycle(remember { currentMode() })
    val shown = statusModes(mode, BricksHomeSettings.statusDriveMode, BricksHomeSettings.statusTerrain)
    val date = if (BricksHomeSettings.statusDate) grDate(rememberToday(), rememberGrLang()) else null
    val status by alerts.collectAsStateWithLifecycle(AlertsStatus.Loading)
    val active = (status as? AlertsStatus.Ok)?.alerts.orEmpty()
    val worst = active.maxOfOrNull { it.severity }
    Box(modifier.fillMaxWidth().height(STATUS_HEIGHT)) {
        Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
            if (date != null) {
                Text(date, maxLines = 1, softWrap = false, style = dateStyle(graphite))
                Spacer(Modifier.width(px(20)))
            }
            // Right after the date: the alerts badge, only for WARNING / CRITICAL (otherwise it takes no room).
            if (worst != null && worst >= Severity.WARNING) {
                AlertsBadge(active.size, worst, graphite)
                Spacer(Modifier.width(px(20)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(px(14)), verticalAlignment = Alignment.CenterVertically) {
                shown.everyday?.let { ModeChip(it.name, everydayIcon(it), graphite) }
                shown.terrain?.let { ModeChip(stringResource(terrainName(it)), terrainIcon(it), graphite) }
            }
        }
        // the middle: the chosen pills, at most two (owner 2026-12-15)
        StatusPillsRow(graphite, pills, pm25, isPhev, Modifier.align(Alignment.Center))
        // the far right: the car link, «Онлайн» / «Нет связи» (owner 2026-12-09, as on the classic home)
        OnlineChip(graphite, Modifier.align(Alignment.CenterEnd))
    }
}

/** The mode the first frame shows; later changes come from the flow. */
private fun currentMode(): DriveMode? = DriveModeSupport.current(TrackingService.lastData.value)

/** Whether the status line has a place at all: at least one of its parts is switched on. */
internal fun statusShown(): Boolean =
    BricksHomeSettings.statusDate || BricksHomeSettings.statusDriveMode || BricksHomeSettings.statusTerrain ||
        BricksHomeSettings.statusPills.isNotEmpty()

@Composable
private fun dateStyle(graphite: Boolean) = if (graphite) {
    grStyle(24f, 400, color = LocalGr.current.textSecondary)
} else {
    brickText(SkinState.palette.textSecondary, FontWeight.Normal).copy(fontSize = fs(24f))
}

/** A chip of the Graphite top bar, or a pill in the skin's colours. */
@Composable
private fun ModeChip(text: String, @DrawableRes icon: Int, graphite: Boolean) {
    if (graphite) {
        val p = LocalGr.current
        Chip(text, lead = { GrIcon(icon, 24f, p.electric) })
        return
    }
    val p = SkinState.palette
    Row(
        Modifier.height(px(56)).background(p.cardSurfaceElevated, RoundedCornerShape(px(28)))
            .padding(start = px(18), end = px(24)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = p.accentGreen, modifier = Modifier.size(px(24)))
        Spacer(Modifier.width(px(12)))
        Text(
            text,
            maxLines = 1,
            softWrap = false,
            style = brickText(p.textPrimary, FontWeight.Medium).copy(fontSize = fs(22f)),
        )
    }
}

@DrawableRes
private fun everydayIcon(mode: DriveMode): Int = when (mode) {
    DriveMode.ECO -> R.drawable.gr_ic_leaf
    DriveMode.SPORT -> R.drawable.gr_ic_speed
    else -> R.drawable.gr_ic_gauge
}

@DrawableRes
private fun terrainIcon(mode: DriveMode): Int = if (mode == DriveMode.SNOW) R.drawable.gr_ic_snow else R.drawable.gr_ic_wheel

@StringRes
internal fun terrainName(mode: DriveMode): Int = when (mode) {
    DriveMode.SNOW -> R.string.bricks_terrain_snow
    DriveMode.SAND -> R.string.bricks_terrain_sand
    DriveMode.MUD -> R.string.bricks_terrain_mud
    DriveMode.MOUNTAIN -> R.string.bricks_terrain_mountain
    DriveMode.ROCK -> R.string.bricks_terrain_rock
    else -> R.string.bricks_terrain_smart
}

/** Local date, re-read once a minute while the screen is started. */
@Composable
private fun rememberToday(): LocalDate {
    var now by remember { mutableStateOf(LocalDate.now()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = LocalDate.now()
                delay(DATE_TICK_MS)
            }
        }
    }
    return now
}
