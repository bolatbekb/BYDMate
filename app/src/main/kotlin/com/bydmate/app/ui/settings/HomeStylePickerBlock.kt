package com.bydmate.app.ui.settings

import com.bydmate.app.ui.home.bricks.art.BrickArts
import com.bydmate.app.ui.skin.AppLook
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.bricks.EnergyShow
import com.bydmate.bricks.MAX_STATUS_PILLS
import com.bydmate.bricks.StatusPill
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.skin.RoundedCornerShape
import com.bydmate.app.ui.home.HomeStyle
import com.bydmate.app.ui.home.HomeStyleState
import com.bydmate.app.ui.graphite.GrMaterial
import com.bydmate.app.ui.graphite.GrFont
import com.bydmate.app.ui.graphite.GrRelief
import com.bydmate.app.ui.graphite.rememberGrLang
import com.bydmate.app.ui.theme.CardSurfaceElevated

/**
 * Settings › Appearance: which home screen the first tab shows, with «Моя панель»'s own rows. The look has its own
 * block, [GraphiteLookBlock]. fork-local.
 */
@Composable
internal fun HomeStylePickerBlock() {
    val context = LocalContext.current
    val styles = HomeStyle.entries
    SectionHeader(text = stringResource(R.string.settings_home_title))
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceElevated),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingChipColumn(
                title = stringResource(R.string.settings_home_title),
                description = stringResource(R.string.settings_home_desc),
                options = styles.map { it.title },
                selectedIndex = styles.indexOf(HomeStyleState.current),
                onSelect = { idx -> HomeStyleState.select(context, styles[idx]) },
            )
            if (HomeStyleState.current == HomeStyle.BRICKS) BricksHomeRows()
        }
    }
}

/** With the «Конструктор» home: its page dots and the parts of its status line. */
@Composable
private fun BricksHomeRows() {
    val context = LocalContext.current
    val s = BricksHomeSettings
    SettingDivider()
    SettingToggleRow(
        title = stringResource(R.string.bricks_set_dots),
        description = stringResource(R.string.bricks_set_dots_desc),
        checked = s.pageDots,
        onCheckedChange = { s.selectPageDots(context, it) },
    )
    SettingToggleRow(
        title = stringResource(R.string.bricks_set_color),
        description = stringResource(R.string.bricks_set_color_desc),
        checked = s.colorful,
        onCheckedChange = { s.selectColorful(context, it) },
    )
    SettingToggleRow(
        title = stringResource(R.string.bricks_set_status_date),
        checked = s.statusDate,
        onCheckedChange = { s.selectStatusDate(context, it) },
    )
    SettingToggleRow(
        title = stringResource(R.string.bricks_set_status_drive),
        description = stringResource(R.string.bricks_set_status_drive_desc),
        checked = s.statusDriveMode,
        onCheckedChange = { s.selectStatusDriveMode(context, it) },
    )
    SettingToggleRow(
        title = stringResource(R.string.bricks_set_status_terrain),
        description = stringResource(R.string.bricks_set_status_terrain_desc),
        checked = s.statusTerrain,
        onCheckedChange = { s.selectStatusTerrain(context, it) },
    )
    StatusPillRows()
}

/** «Показатели в верхней строке»: up to two pills in the middle of the status line; the rest wait for a free place. */
@Composable
private fun StatusPillRows() {
    val context = LocalContext.current
    val s = BricksHomeSettings
    SettingDivider()
    Text(stringResource(R.string.status_pills_title), style = MaterialTheme.typography.titleSmall)
    Text(
        stringResource(R.string.status_pills_desc),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val rows = listOf(
        Triple(StatusPill.TEMPS, R.string.status_pill_temps, R.string.status_pill_temps_desc),
        Triple(StatusPill.PM25, R.string.status_pill_pm25, R.string.status_pill_pm25_desc),
        Triple(StatusPill.ENERGY, R.string.status_pill_energy, R.string.status_pill_energy_desc),
        Triple(StatusPill.RANGE, R.string.status_pill_range, R.string.status_pill_range_desc),
        Triple(StatusPill.SYSTEM, R.string.status_pill_system, R.string.status_pill_system_desc),
    )
    for ((pill, title, desc) in rows) {
        val on = pill in s.statusPills
        SettingToggleRow(
            title = stringResource(title),
            description = stringResource(desc),
            checked = on,
            onCheckedChange = { s.toggleStatusPill(context, pill) },
            enabled = on || s.statusPills.size < MAX_STATUS_PILLS,
        )
        if (pill == StatusPill.ENERGY && on) {
            val shows = EnergyShow.entries
            SettingChipRow(
                title = stringResource(R.string.status_energy_show),
                options = listOf(
                    stringResource(R.string.status_energy_level),
                    stringResource(R.string.status_energy_remain),
                    stringResource(R.string.status_energy_to_full),
                    stringResource(R.string.status_energy_to_full_pct),
                ),
                selectedIndex = shows.indexOf(s.energyShow),
                onSelect = { s.selectEnergyShow(context, shows[it]) },
            )
        }
    }
}

/**
 * Settings › Appearance, below «Цвета приложения»: «Оформление» — the type and the cards' material, relief and 2.5D edges,
 * for any colour scheme and any home (owner 2026-12-09; the colours themselves are «Цвета приложения»).
 */
@Composable
internal fun GraphiteLookBlock() {
    SectionHeader(text = stringResource(R.string.fork_look_title))
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceElevated),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GraphiteLookRows()
        }
    }
}

/** «Оформление»: the type («По схеме» keeps the scheme's own), then the cards' material, relief and 2.5D edges. */
@Composable
private fun GraphiteLookRows() {
    val context = LocalContext.current
    val lang = rememberGrLang()
    val materials = GrMaterial.entries
    val reliefs = GrRelief.entries
    val skinFont = stringResource(R.string.fork_look_font_skin)
    SettingChipRow(
        title = stringResource(R.string.home_gr_set_font),
        // Font names are names, the same in every language; «По схеме» is translated.
        options = GrFont.entries.map { if (it == GrFont.SKIN) skinFont else it.title },
        selectedIndex = GrFont.entries.indexOf(AppLook.font),
        onSelect = { AppLook.selectFont(context, GrFont.entries[it]) },
    )
    SettingChipColumn(
        title = stringResource(R.string.home_gr_set_material),
        description = stringResource(R.string.fork_look_material_desc),
        options = materials.map { it.title(lang) },
        selectedIndex = materials.indexOf(AppLook.material),
        onSelect = { AppLook.selectMaterial(context, materials[it]) },
    )
    SettingChipRow(
        title = stringResource(R.string.home_gr_set_relief),
        options = reliefs.map { it.title(lang) },
        selectedIndex = reliefs.indexOf(AppLook.relief),
        onSelect = { AppLook.selectRelief(context, reliefs[it]) },
    )
    val arts = BrickArts.ALL
    SettingChipRow(
        title = stringResource(R.string.fork_look_art),
        options = arts.map { stringResource(artTitleRes(it.id)) },
        selectedIndex = arts.indexOf(BrickArts.byId(AppLook.art)),
        onSelect = { AppLook.selectArt(context, arts[it].id) },
    )
    SettingToggleRow(
        title = stringResource(R.string.home_gr_set_edges),
        description = stringResource(R.string.home_gr_set_edges_desc),
        checked = AppLook.edges25d,
        onCheckedChange = { AppLook.selectEdges25d(context, it) },
    )
}

/** The name of a set of icons and graphs ([BrickArts]) in «Оформление». */
private fun artTitleRes(id: String): Int = when (id) {
    BrickArts.SEGMENTS.id -> R.string.fork_look_art_segments
    else -> R.string.fork_look_art_standard
}
