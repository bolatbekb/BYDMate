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
import com.bydmate.app.data.autoservice.Pm25
import com.bydmate.app.fork.bricks.visibleBricks
import com.bydmate.app.ui.home.MusicControls
import com.bydmate.app.ui.home.NowPlaying
import com.bydmate.app.ui.home.RetroTab
import com.bydmate.app.ui.home.bricks.custom.cluster.ClusterBrick
import com.bydmate.app.ui.home.bricks.custom.disus.DisusBrick
import com.bydmate.app.ui.home.bricks.custom.phev.PhevRangeBrick
import com.bydmate.app.ui.home.bricks.custom.graphite.GraphiteBrick
import com.bydmate.app.ui.home.bricks.custom.twoenergies.TwoEnergiesBrick
import com.bydmate.app.ui.home.bricks.custom.navmap.NavMapBrick
import com.bydmate.app.ui.graphite.FitText
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickPage
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.CellRect
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.enabledKeys
import com.bydmate.bricks.groupView
import com.bydmate.bricks.shape
import com.bydmate.bricks.sizeOf
import com.bydmate.bricks.sizedLayout
import kotlinx.coroutines.flow.Flow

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
    val pm25: Flow<Pm25?>,
)

/** Every enabled metric of the visible bricks of [page]: the value snapshot, so a drawn value never dashes. */
internal fun pageKeys(page: BrickPage?, isPhev: Boolean, cellDiag: Boolean): Set<String> =
    (page?.let { visibleBricks(it, isPhev) }).orEmpty()
        .flatMap { b -> BrickTypes.byId(b.typeId)?.let { enabledKeys(b.settings, it, isPhev, cellDiag) }.orEmpty() }
        .toSet()

/**
 * Only the metrics the visible bricks actually draw at their size: the page's extra sources follow these
 * ([pageKeys] stays whole for the value snapshot), so a size-hidden metric (the «+N») never keeps its
 * source — the coolant poll, the motor temperatures, the cells — running off screen.
 */
internal fun pageExtraKeys(page: BrickPage?, isPhev: Boolean, cellDiag: Boolean): Set<String> =
    (page?.let { visibleBricks(it, isPhev) }).orEmpty()
        .flatMapTo(HashSet()) { brickShownKeys(it, isPhev, cellDiag) }

/**
 * The metric keys [b] draws at its size. A standard metric group draws exactly [sizedLayout]'s hero, graph
 * and small tiles (the runtime width and the sentinel filter only drop more, never add), so that set is a
 * safe superset of what shows. A dial group ([BrickTypes.SPEEDO]/[BrickTypes.ENGINE]/[BrickTypes.MOTORS])
 * measures its rest grid at runtime, so only its compact hero-only sizes are reduced; its box sizes keep
 * the whole set. Every other kind self-gates its own heavy collectors, so it keeps its full enabled set.
 */
internal fun brickShownKeys(b: BrickInstance, isPhev: Boolean, cellDiag: Boolean): List<String> {
    val spec = BrickTypes.byId(b.typeId) ?: return emptyList()
    val enabled = enabledKeys(b.settings, spec, isPhev, cellDiag)
    if (brickKind(b.typeId) != BrickKind.GROUP) return enabled
    val size = sizeOf(b.rect) ?: return enabled
    val dial = b.typeId == BrickTypes.SPEEDO || b.typeId == BrickTypes.ENGINE || b.typeId == BrickTypes.MOTORS
    if (dial && size.shape != SizeShape.TINY && size.shape != SizeShape.ROW) return enabled
    val lay = sizedLayout(enabled, b.settings.hero, size, { groupView(b.settings, spec, it, size) })
    return listOfNotNull(lay.hero, lay.graph) + lay.small
}

/** How a brick type is drawn: the metric groups, the panels, the schemas and the bricks with their own design. */
enum class BrickKind {
    GROUP, PHEV_RANGE, SCHEMA, PERIOD, HEALTH, SINGLE, PLAYER, BUTTONS, CLOCK, WEATHER, NAVIGATOR, PHOTOS, MESSAGES, CLIMATE_KEYS, CLUSTER, TWO_ENERGIES, GRAPHITE, NAV_MAP, DISUS,
    UNKNOWN,
}

/** The kind of [typeId]; a type this build does not know is [BrickKind.UNKNOWN]. */
@Suppress("CyclomaticComplexMethod") // a flat type to kind table
internal fun brickKind(typeId: String): BrickKind = when (typeId) {
    BrickTypes.BATTERY, BrickTypes.CLIMATE, BrickTypes.TRIP,
    BrickTypes.RANGE, BrickTypes.CHARGING, BrickTypes.DRIVE,
    BrickTypes.SPEEDO, BrickTypes.ENGINE, BrickTypes.MOTORS,
    -> BrickKind.GROUP
    BrickTypes.PHEV -> BrickKind.PHEV_RANGE
    BrickTypes.TYRES, BrickTypes.BODY, BrickTypes.CABIN -> BrickKind.SCHEMA
    BrickTypes.PERIOD -> BrickKind.PERIOD
    BrickTypes.HEALTH -> BrickKind.HEALTH
    BrickTypes.SINGLE -> BrickKind.SINGLE
    BrickTypes.PLAYER -> BrickKind.PLAYER
    BrickTypes.BUTTONS -> BrickKind.BUTTONS
    BrickTypes.CLOCK -> BrickKind.CLOCK
    BrickTypes.WEATHER -> BrickKind.WEATHER
    BrickTypes.NAVIGATOR -> BrickKind.NAVIGATOR
    BrickTypes.PHOTOS -> BrickKind.PHOTOS
    BrickTypes.MESSAGES -> BrickKind.MESSAGES
    BrickTypes.CLIMATE_KEYS -> BrickKind.CLIMATE_KEYS
    BrickTypes.CLUSTER -> BrickKind.CLUSTER
    BrickTypes.TWO_ENERGIES -> BrickKind.TWO_ENERGIES
    BrickTypes.GRAPHITE -> BrickKind.GRAPHITE
    BrickTypes.NAV_MAP -> BrickKind.NAV_MAP
    BrickTypes.DISUS -> BrickKind.DISUS
    else -> BrickKind.UNKNOWN
}

/** One brick by its kind ([brickKind]); [cells] is where it sits on the grid. */
@Composable
@Suppress("UNUSED_PARAMETER") // cells: the bricks read their size from instance.rect
fun BrickHost(instance: BrickInstance, values: Map<String, MetricValue?>, cells: CellRect, deps: BrickDeps) {
    val spec = BrickTypes.byId(instance.typeId)
    when (brickKind(instance.typeId)) {
        BrickKind.GROUP -> if (spec != null) StandardGroupBrick(instance, spec, values) else PlaceholderBrick(instance)
        BrickKind.PHEV_RANGE -> PhevRangeBrick(values)
        BrickKind.PERIOD -> if (spec != null) PeriodBrick(instance, spec, values) else PlaceholderBrick(instance)
        BrickKind.SCHEMA -> if (spec != null) SchemaBrick(instance, spec, values) else PlaceholderBrick(instance)
        BrickKind.HEALTH -> if (spec != null) HealthBrick(instance, spec, values) else PlaceholderBrick(instance)
        BrickKind.SINGLE -> SingleValueBrick(instance, values)
        BrickKind.PLAYER -> PlayerBrick(instance, deps)
        BrickKind.BUTTONS -> ButtonsBrick(instance, deps)
        BrickKind.CLOCK -> ClockBrick(instance)
        BrickKind.WEATHER -> WeatherBrick(instance)
        BrickKind.NAVIGATOR -> NavigatorBrick(instance)
        BrickKind.PHOTOS -> PhotoSliderBrick(instance)
        BrickKind.MESSAGES -> MessagesBrick(instance)
        BrickKind.CLIMATE_KEYS -> ClimateKeysBrick(instance)
        BrickKind.CLUSTER -> ClusterBrick(values)
        BrickKind.TWO_ENERGIES -> TwoEnergiesBrick()
        BrickKind.GRAPHITE -> GraphiteBrick(instance, deps)
        BrickKind.NAV_MAP -> NavMapBrick(instance)
        BrickKind.DISUS -> DisusBrick()
        BrickKind.UNKNOWN -> PlaceholderBrick(instance)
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

/** A brick whose design has not arrived (or an unknown type): a card with the brick's name. */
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
