package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.BorderStroke
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.EnergyShow
import com.bydmate.bricks.MAX_STATUS_PILLS
import com.bydmate.bricks.StatusPill

/**
 * «Настройки панели» — the home's own settings in the editor (owner 2026-12-25: moved here from Settings › Appearance):
 * the page dots, the coloured values, the status line (date, drive mode, terrain) and its pills. Each change applies
 * at once (they are the home's settings, not the page's: «Отмена» does not take them back). fork-local.
 */
@Composable
internal fun PanelSettingsPanel(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val p = SkinState.palette
    Card(
        // the panel takes its own taps, so they do not reach the grid under it
        modifier = modifier.clickable(remember { MutableInteractionSource() }, indication = null) {},
        shape = LocalBrickSkin.current.card,
        colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
        border = sidePanelBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = SIDE_PANEL_ELEVATION),
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
            SectionTitle(stringResource(R.string.bricks_panel_settings))
            Spacer(Modifier.height(14.dp))
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                panelRows()
                pillRows()
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                EditTextKey(stringResource(R.string.bricks_set_close), accent = true, onClick = onClose)
            }
        }
    }
}

private fun LazyListScope.panelRows() {
    item(key = "dots") {
        val c = LocalContext.current
        CheckRow(R.string.bricks_set_dots, R.string.bricks_set_dots_desc, BricksHomeSettings.pageDots) {
            BricksHomeSettings.selectPageDots(c, it)
        }
    }
    item(key = "color") {
        val c = LocalContext.current
        CheckRow(R.string.bricks_set_color, R.string.bricks_set_color_desc, BricksHomeSettings.colorful) {
            BricksHomeSettings.selectColorful(c, it)
        }
    }
    item(key = "date") {
        val c = LocalContext.current
        CheckRow(R.string.bricks_set_status_date, null, BricksHomeSettings.statusDate) { BricksHomeSettings.selectStatusDate(c, it) }
    }
    item(key = "drive") {
        val c = LocalContext.current
        CheckRow(R.string.bricks_set_status_drive, R.string.bricks_set_status_drive_desc, BricksHomeSettings.statusDriveMode) {
            BricksHomeSettings.selectStatusDriveMode(c, it)
        }
    }
    item(key = "terrain") {
        val c = LocalContext.current
        CheckRow(R.string.bricks_set_status_terrain, R.string.bricks_set_status_terrain_desc, BricksHomeSettings.statusTerrain) {
            BricksHomeSettings.selectStatusTerrain(c, it)
        }
    }
}

/** The pills of the status line: up to [MAX_STATUS_PILLS] on; the battery pill's «what to show» under it. */
private fun LazyListScope.pillRows() {
    item(key = "pillsTitle") { SectionTitle(stringResource(R.string.status_pills_title)) }
    item(key = "pillsNote") { RowNote(stringResource(R.string.status_pills_desc)) }
    val rows = listOf(
        Triple(StatusPill.TEMPS, R.string.status_pill_temps, R.string.status_pill_temps_desc),
        Triple(StatusPill.PM25, R.string.status_pill_pm25, R.string.status_pill_pm25_desc),
        Triple(StatusPill.ENERGY, R.string.status_pill_energy, R.string.status_pill_energy_desc),
        Triple(StatusPill.RANGE, R.string.status_pill_range, R.string.status_pill_range_desc),
        Triple(StatusPill.SYSTEM, R.string.status_pill_system, R.string.status_pill_system_desc),
    )
    for ((pill, title, desc) in rows) {
        item(key = "pill-${pill.id}") {
            val c = LocalContext.current
            val on = pill in BricksHomeSettings.statusPills
            CheckRow(title, desc, on, enabled = on || BricksHomeSettings.statusPills.size < MAX_STATUS_PILLS) {
                BricksHomeSettings.toggleStatusPill(c, pill)
            }
        }
        if (pill == StatusPill.ENERGY) item(key = "energyShow") { EnergyShowRow() }
    }
}

@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun EnergyShowRow() {
    if (StatusPill.ENERGY !in BricksHomeSettings.statusPills) return
    val c = LocalContext.current
    val names = mapOf(
        EnergyShow.LEVEL to R.string.status_energy_level, EnergyShow.REMAIN to R.string.status_energy_remain,
        EnergyShow.TO_FULL to R.string.status_energy_to_full, EnergyShow.TO_FULL_PCT to R.string.status_energy_to_full_pct,
    )
    Column(Modifier.padding(start = 56.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RowNote(stringResource(R.string.status_energy_show))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // a choice with no name here (a newer one) is simply not offered
            for (show in EnergyShow.entries) {
                val name = names[show] ?: continue
                EditTextKey(stringResource(name), accent = BricksHomeSettings.energyShow == show) {
                    BricksHomeSettings.selectEnergyShow(c, show)
                }
            }
        }
    }
}

/** A row with a check key, its title and, under it, what it does. */
@Composable
private fun CheckRow(
    @StringRes title: Int,
    @StringRes desc: Int?,
    on: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val label = stringResource(title)
        RowKey(if (on) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, label, on = on, enabled = enabled) {
            onChange(!on)
        }
        Column(Modifier.weight(1f)) {
            RowLabel(label, muted = !on)
            if (desc != null) RowNote(stringResource(desc))
        }
    }
}

/** The side panels of the editor (a brick's settings, the panel's) stand out of the grid: an accent edge and a shadow. */
@Composable
internal fun sidePanelBorder(): BorderStroke = BorderStroke(2.dp, SkinState.palette.accentGreen.copy(alpha = SIDE_PANEL_EDGE_ALPHA))

internal val SIDE_PANEL_ELEVATION = 16.dp
private const val SIDE_PANEL_EDGE_ALPHA = 0.6f
