package com.bydmate.app.ui.home.bricks.custom.twoenergies

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.hilt.navigation.compose.hiltViewModel
import com.bydmate.app.fork.range.ui.HomeRangeViewModel
import com.bydmate.app.ui.dashboard.DashboardViewModel
import com.bydmate.app.ui.home.bricks.BrickCard
import com.bydmate.app.ui.home.layers.LayersHome
import com.bydmate.app.ui.home.layers.layersCompact
import com.bydmate.app.ui.home.rememberHomeData

/**
 * «Две энергии» as a brick of «Моя панель» (owner 2026-12-09): the «Слои» home itself — the Blade pack and the
 * sliced tank in 3D, the totals, the climate and the engines — on the whole page, from the same home data the theme
 * reads (one builder, [rememberHomeData]). The theme stays in «Внешний вид» as it is. A flat page (a 2560×1208 screen)
 * takes the home's compact layout, which fills the width; a tall one the theme's own. Its parts are its design (fixed).
 */
@Composable
internal fun TwoEnergiesBrick(
    viewModel: DashboardViewModel = hiltViewModel(),
    rng: HomeRangeViewModel = hiltViewModel(),
) {
    val data by rememberHomeData(viewModel, rng)
    BrickCard {
        BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
            // a flat page (2560×1208: ~2512×800) takes the compact layout, so the theme fills the width
            LayersHome(data, compact = layersCompact(maxWidth.value, maxHeight.value), rng = rng)
        }
    }
}
