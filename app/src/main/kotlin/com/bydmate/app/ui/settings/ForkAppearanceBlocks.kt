package com.bydmate.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.edit.WeatherLocationRow
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.skin.RoundedCornerShape
import com.bydmate.app.ui.theme.CardSurfaceElevated

/**
 * The fork's blocks inside the author's Settings › Appearance (5.0.0): home screen style, the weather location, app
 * colours, the Graphite look, then the saved looks. fork-local.
 */
@Composable
internal fun ForkAppearanceBlocks() {
    HomeStylePickerBlock()
    WeatherLocationBlock()
    SkinPickerBlock()
    GraphiteLookBlock()
    LookSnapshotsBlock()
}

/**
 * The one app-wide weather location, set here regardless of the home theme (so a «Моя панель» with only the
 * cluster, or no weather brick, can still choose it): a city pins the forecast, cleared follows the car's GPS.
 */
@Composable
private fun WeatherLocationBlock() {
    SectionHeader(text = stringResource(R.string.bricks_title_weather))
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceElevated),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WeatherLocationRow()
        }
    }
}
