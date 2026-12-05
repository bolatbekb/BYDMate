package com.bydmate.app.ui.settings

import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.bydmate.app.R
import com.bydmate.app.fork.alerts.center.SourcePref
import com.bydmate.app.fork.alerts.center.AlertSettings
import com.bydmate.app.fork.alerts.model.AlertBlock
import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.ui.ActiveAlerts
import com.bydmate.app.ui.home.bricks.LocalBricksPsi
import com.bydmate.app.ui.tech.TyrePressureUnit
import com.bydmate.app.fork.alerts.ui.AlertsSettingsViewModel
import com.bydmate.app.fork.alerts.ui.AlertsViewModel
import com.bydmate.app.fork.alerts.source.Readiness
import com.bydmate.app.fork.alerts.ui.blockLabel
import com.bydmate.app.fork.alerts.ui.readinessLabel
import com.bydmate.app.fork.alerts.ui.severityLabel
import com.bydmate.app.fork.alerts.ui.sourceTitle
import com.bydmate.app.ui.openOverlayPermissionOrToast
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.skin.RoundedCornerShape
import com.bydmate.app.ui.theme.CardSurfaceElevated
import com.bydmate.app.ui.theme.SkinState

/** Rail icon; lives here so SettingsScreen.kt needs no extra import. fork-local. */
internal val AlertsSectionIcon: ImageVector get() = Icons.Outlined.NotificationsActive

/**
 * Settings › «Предупреждения»: who may send. Sources are grouped by block; each has on/off and a
 * minimum level (send from this level up). Storage carries its free-space threshold. fork-local.
 */
@Composable
internal fun AlertsSection(
    vm: AlertsSettingsViewModel = hiltViewModel(),
    alertsVm: AlertsViewModel = hiltViewModel(),
) {
    val config by vm.config.collectAsStateWithLifecycle()
    val readiness by vm.readiness.collectAsStateWithLifecycle() // fork: source readiness
    val active by alertsVm.active.collectAsStateWithLifecycle()
    val pressureUnit by alertsVm.pressureUnit.collectAsStateWithLifecycle()
    SectionHeader(text = stringResource(R.string.fork_alerts_settings_title))
    // Provide the bar/psi setting here (this screen is not under the bricks home) so a tyre-pressure alert
    // reads in the chosen unit, like the home. fork-local.
    CompositionLocalProvider(LocalBricksPsi provides (pressureUnit == TyrePressureUnit.Unit.PSI)) {
        ActiveAlerts(active, nowMs = System.currentTimeMillis(), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
    }
    SettingHint(text = stringResource(R.string.fork_alerts_settings_hint))
    SettingToggleRow(
        title = stringResource(R.string.fork_alerts_background),
        checked = config.background,
        onCheckedChange = { vm.setBackground(it) },
    )
    if (config.background) NoOverlayHint()
    val popupLevels = listOf(Severity.CRITICAL, Severity.WARNING)
    SettingChipRow(
        title = stringResource(R.string.fork_alerts_popup_level),
        options = listOf(
            stringResource(R.string.fork_alerts_popup_critical),
            stringResource(R.string.fork_alerts_popup_warning),
        ),
        selectedIndex = popupLevels.indexOf(config.popupLevel).coerceAtLeast(0),
        onSelect = { vm.setPopupLevel(popupLevels[it]) },
        enabled = config.background,
    )
    AlertBlock.entries.forEach { block ->
        val ids = AlertSourceId.entries.filter { it.block == block }
        if (ids.isEmpty()) return@forEach
        SettingSubhead(blockLabel(block))
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceElevated),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                ids.forEachIndexed { index, id ->
                    if (index > 0) SettingDivider()
                    val pref = config.sources[id] ?: SourcePref(true, Severity.INFO)
                    SourceRows(vm, id, pref, config.storageWarnPercent, readiness[id] ?: Readiness.Working) // fork: source readiness
                }
            }
        }
    }
}

/** «Нет разрешения показывать поверх окон» + the author's button to the system screen; rechecked on resume. */
@Composable
private fun NoOverlayHint() {
    val context = LocalContext.current
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val granted = remember(state) { Settings.canDrawOverlays(context) }
    if (granted) return
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.weight(1f)) { SettingHint(text = stringResource(R.string.fork_alerts_no_overlay)) }
        TextButton(onClick = { context.openOverlayPermissionOrToast() }) {
            Text(stringResource(R.string.automation_overlay_open_settings), color = SkinState.palette.accentGreen, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SourceRows(vm: AlertsSettingsViewModel, id: AlertSourceId, pref: SourcePref, storageWarn: Int, readiness: Readiness) {
    SettingToggleRow(
        title = sourceTitle(id),
        checked = pref.enabled,
        onCheckedChange = { vm.setEnabled(id, it) },
    )
    // fork: muted caption when the source is not fully working
    when (readiness) {
        Readiness.Working -> Unit
        is Readiness.NeedsSetup -> SettingHint(text = readinessLabel(readiness.hint))
        is Readiness.Unavailable -> SettingHint(text = readinessLabel(readiness.hint))
    }
    val levels = Severity.entries
    SettingChipRow(
        title = stringResource(R.string.fork_alerts_min_severity),
        options = levels.map { severityLabel(it) },
        selectedIndex = levels.indexOf(pref.minSeverity),
        onSelect = { vm.setMinSeverity(id, levels[it]) },
        enabled = pref.enabled,
    )
    if (id == AlertSourceId.STORAGE_FREE) {
        SettingSliderRow(
            title = stringResource(R.string.fork_alerts_storage_threshold),
            value = storageWarn.toFloat(),
            onValueChange = { vm.setStorageWarnPercent(it.toInt()) },
            valueRange = AlertSettings.STORAGE_WARN_MIN.toFloat()..AlertSettings.STORAGE_WARN_MAX.toFloat(),
            valueLabel = stringResource(R.string.fork_alerts_percent, storageWarn),
            steps = AlertSettings.STORAGE_WARN_MAX - AlertSettings.STORAGE_WARN_MIN - 1,
            enabled = pref.enabled,
        )
    }
}
