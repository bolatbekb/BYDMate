package com.bydmate.app.ui.settings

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
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.skin.RoundedCornerShape
import com.bydmate.app.ui.home.HomeStyle
import com.bydmate.app.ui.home.HomeStyleState
import com.bydmate.app.ui.home.graphite.GraphiteLookState
import com.bydmate.app.ui.home.graphite.GrMaterial
import com.bydmate.app.ui.home.graphite.GrFont
import com.bydmate.app.ui.home.graphite.GrRelief
import com.bydmate.app.ui.home.graphite.GrScheme
import com.bydmate.app.ui.home.graphite.rememberGrLang
import com.bydmate.app.ui.home.bricks.edit.WeatherCityEditor
import com.bydmate.app.ui.home.bricks.edit.WeatherPlaceLine
import com.bydmate.app.ui.theme.CardSurfaceElevated
import com.bydmate.app.ui.theme.Skin
import com.bydmate.app.ui.theme.SkinState

/**
 * Settings › Appearance: which home screen the first tab shows; «Плеер слева» and «Погода вместо фото»
 * only with the Graphite home, the one screen they change. The Graphite look has its own block, [GraphiteLookBlock]. fork-local.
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
            if (mediaLeftShown(HomeStyleState.current)) {
                SettingDivider()
                SettingToggleRow(
                    title = stringResource(R.string.home_gr_set_media_left),
                    description = stringResource(R.string.home_gr_set_media_left_desc),
                    checked = GraphiteLookState.mediaLeft,
                    onCheckedChange = { GraphiteLookState.selectMediaLeft(context, it) },
                )
                GraphiteWeatherRows()
            }
            if (HomeStyleState.current == HomeStyle.BRICKS) BricksHomeRows()
        }
    }
}

/**
 * With the Graphite home: «Погода вместо фото», and while it is on the card's city for when there is no
 * GPS (the «Погода» brick's editor) and where the weather comes from now.
 */
@Composable
private fun GraphiteWeatherRows() {
    val context = LocalContext.current
    SettingDivider()
    SettingToggleRow(
        title = stringResource(R.string.home_gr_set_weather),
        description = stringResource(R.string.home_gr_set_weather_desc),
        checked = GraphiteLookState.weatherCard,
        onCheckedChange = { GraphiteLookState.selectWeatherCard(context, it) },
    )
    if (GraphiteLookState.weatherCard) {
        WeatherCityEditor(GraphiteLookState.weatherCity) { GraphiteLookState.selectWeatherCity(context, it) }
        WeatherPlaceLine(GraphiteLookState.weatherCity)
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
}

/**
 * Settings › Appearance, below «Цвета приложения»: the Graphite look as a block of its own. It shows
 * with the Graphite home or the «Graphite» app skin, which follows it (owner, 2026-11-19).
 */
@Composable
internal fun GraphiteLookBlock() {
    val home = HomeStyleState.current
    val skin = SkinState.selected
    if (!graphiteLookShown(home, skin)) return
    val only = schemeOnly(home, skin)
    // A name: the same in every language.
    SectionHeader(text = if (only) HomeStyle.LAYERS.title else "Graphite")
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceElevated),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GraphiteLookRows(only)
        }
    }
}

/**
 * The Graphite look rows show with the Graphite home or the «Graphite» skin, which follows them, and with
 * the «Две энергии» home, which takes its colours from the scheme (owner, 2026-11-30).
 */
internal fun graphiteLookShown(home: HomeStyle, skin: Skin): Boolean =
    home == HomeStyle.GRAPHITE || home == HomeStyle.LAYERS || skin.isGraphite

/** With the «Две энергии» home and a non-Graphite skin only the scheme applies there: that row alone. */
internal fun schemeOnly(home: HomeStyle, skin: Skin): Boolean = home == HomeStyle.LAYERS && !skin.isGraphite

/**
 * The hint under «Цветовая схема»: the scheme colours the Graphite home and, with the «Graphite»
 * skin, the whole app; with any other skin the app follows «Цвета приложения».
 */
internal fun schemeHint(skin: Skin, home: HomeStyle = HomeStyle.GRAPHITE): Int = when {
    skin.isGraphite -> R.string.home_gr_set_scheme_desc_app
    home == HomeStyle.LAYERS -> R.string.fork_layers_scheme_desc
    else -> R.string.home_gr_set_scheme_desc
}

/** «Плеер слева» moves the Graphite home's player only, so it shows with that home alone. */
internal fun mediaLeftShown(home: HomeStyle): Boolean = home == HomeStyle.GRAPHITE

/**
 * The Graphite home's own look. The rest of the app keeps the skin from «Цвета приложения»,
 * unless that skin is «Graphite»: then the app follows this look too.
 */
@Composable
private fun GraphiteLookRows(schemeOnly: Boolean) {
    val context = LocalContext.current
    val lang = rememberGrLang()
    val schemes = GrScheme.entries
    val materials = GrMaterial.entries
    val reliefs = GrRelief.entries
    SettingChipColumn(
        title = stringResource(R.string.home_gr_set_scheme),
        description = stringResource(schemeHint(SkinState.selected, HomeStyleState.current)),
        // Scheme names are names: the same in every language.
        options = schemes.map { it.title },
        selectedIndex = schemes.indexOf(GraphiteLookState.scheme),
        onSelect = { GraphiteLookState.selectScheme(context, schemes[it]) },
    )
    if (schemeOnly) return
    SettingChipRow(
        title = stringResource(R.string.home_gr_set_font),
        // Font names are names: the same in every language.
        options = GrFont.entries.map { it.title },
        selectedIndex = GrFont.entries.indexOf(GraphiteLookState.font),
        onSelect = { GraphiteLookState.selectFont(context, GrFont.entries[it]) },
    )
    SettingChipColumn(
        title = stringResource(R.string.home_gr_set_material),
        description = stringResource(R.string.home_gr_set_material_desc),
        options = materials.map { it.title(lang) },
        selectedIndex = materials.indexOf(GraphiteLookState.material),
        onSelect = { GraphiteLookState.selectMaterial(context, materials[it]) },
    )
    SettingChipRow(
        title = stringResource(R.string.home_gr_set_relief),
        options = reliefs.map { it.title(lang) },
        selectedIndex = reliefs.indexOf(GraphiteLookState.relief),
        onSelect = { GraphiteLookState.selectRelief(context, reliefs[it]) },
    )
    SettingToggleRow(
        title = stringResource(R.string.home_gr_set_edges),
        description = stringResource(R.string.home_gr_set_edges_desc),
        checked = GraphiteLookState.edges25d,
        onCheckedChange = { GraphiteLookState.selectEdges25d(context, it) },
    )
}
