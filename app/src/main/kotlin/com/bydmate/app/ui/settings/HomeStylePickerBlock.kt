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
            if (HomeStyleState.current == HomeStyle.BRICKS) {
                // owner 2026-12-25: the panel's own settings live on the panel (long press → ⚙ «Настройки»)
                Text(
                    stringResource(R.string.bricks_panel_settings_moved),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** With the «Конструктор» home: its page dots and the parts of its status line. */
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
