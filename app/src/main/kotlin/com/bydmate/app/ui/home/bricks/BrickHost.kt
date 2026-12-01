@file:Suppress("MatchingDeclarationName") // BrickDeps is the small input type of the host

package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bydmate.app.fork.bricks.visibleBricks
import com.bydmate.app.ui.home.MusicControls
import com.bydmate.app.ui.home.NowPlaying
import com.bydmate.app.ui.home.RetroTab
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickPage
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.CellRect
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.enabledKeys

/**
 * What bricks other than the metric groups need from the home: the music, the app's tabs, and
 * [launchApp], which starts an installed app by its package.
 */
data class BrickDeps(
    val music: State<NowPlaying>,
    val controls: MusicControls,
    val tabs: List<RetroTab>,
    val onTab: (RetroTab) -> Unit,
    val launchApp: (String) -> Unit,
)

/** Every metric the visible bricks of [page] show: the one subscription of the current page. */
internal fun pageKeys(page: BrickPage?, isPhev: Boolean, leopard5: Boolean): Set<String> =
    (page?.let { visibleBricks(it, isPhev) }).orEmpty()
        .flatMap { b -> BrickTypes.byId(b.typeId)?.let { enabledKeys(b.settings, it, isPhev, leopard5) }.orEmpty() }
        .toSet()

/** One brick by its type; [cells] is where it sits on the grid. */
@Composable
@Suppress("UNUSED_PARAMETER") // cells: the bricks read their size from instance.rect
fun BrickHost(instance: BrickInstance, values: Map<String, MetricValue?>, cells: CellRect, deps: BrickDeps) {
    val spec = BrickTypes.byId(instance.typeId)
    when (instance.typeId) {
        BrickTypes.BATTERY, BrickTypes.CLIMATE, BrickTypes.TRIP, BrickTypes.PHEV ->
            if (spec != null) StandardGroupBrick(instance, spec, values) else PlaceholderBrick(instance)
        BrickTypes.SINGLE -> SingleValueBrick(instance, values)
        BrickTypes.PLAYER -> PlayerBrick(instance, deps)
        BrickTypes.BUTTONS -> ButtonsBrick(instance, deps)
        BrickTypes.CLOCK -> ClockBrick(instance)
        BrickTypes.WEATHER -> WeatherBrick(instance)
        else -> PlaceholderBrick(instance)
    }
}

/**
 * The card every brick is drawn on: the skin's Card (for «Graphite» the Graphite home's card in the live
 * look: material, relief, 2.5D edges) in the skin's card colour and corners, filling the brick's cells.
 */
@Composable
internal fun BrickCard(content: @Composable ColumnScope.() -> Unit) {
    val p = SkinState.palette
    Card(
        modifier = Modifier.fillMaxSize(),
        shape = LocalBrickSkin.current.card,
        colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
        content = content,
    )
}

/** Player and buttons until their own designs arrive: a card with the brick's name. */
@Composable
private fun PlaceholderBrick(instance: BrickInstance) {
    val p = SkinState.palette
    BrickCard {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            FitText(
                text = instance.settings.title ?: stringResource(brickTitleRes(instance.typeId)),
                style = brickText(p.textMuted, FontWeight.Medium),
                maxSize = 32f, minSize = 20f, modifier = Modifier,
            )
        }
    }
}
