package com.bydmate.app.ui.home.bricks.custom.graphite

import com.bydmate.app.fork.air.AirTrackSettings
import com.bydmate.app.ui.skin.AppLook
import com.bydmate.app.ui.theme.SkinState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.fork.range.ui.HomeRangeViewModel
import com.bydmate.app.ui.dashboard.DashboardViewModel
import com.bydmate.app.ui.home.bricks.BrickDeps
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.home.common.LocalMockupExtra
import com.bydmate.app.ui.home.common.px
import com.bydmate.app.ui.graphite.EnergyCard
import com.bydmate.app.ui.graphite.GalleryCard
import com.bydmate.app.ui.graphite.GraphiteViewModel
import com.bydmate.app.ui.graphite.GraphiteWeatherCard
import com.bydmate.app.ui.graphite.LocalGr
import com.bydmate.app.ui.graphite.LocalGrLang
import com.bydmate.app.ui.graphite.LocalGrLook
import com.bydmate.app.ui.graphite.MediaCard
import com.bydmate.app.ui.graphite.RangeCard
import com.bydmate.app.ui.graphite.SIDE_COLUMN
import com.bydmate.app.ui.graphite.TempsCard
import com.bydmate.app.ui.graphite.TripCard
import com.bydmate.app.ui.graphite.bottomCardHeight
import com.bydmate.app.ui.graphite.pm25Sides
import com.bydmate.app.ui.graphite.rememberGrLang
import com.bydmate.app.ui.home.rememberHomeData
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.GrBlock
import com.bydmate.bricks.GrSlot
import com.bydmate.bricks.GraphiteTile
import com.bydmate.bricks.WxArrangement
import com.bydmate.bricks.graphiteArrangement

/** The Graphite home's card row in mockup px: 2560 less its 2 × 32 side padding. */
internal const val TILE_W = 2496f

/** The home's card row on the car (1080 less the top bar, the paddings and a gap): the least the brick lays out. */
internal const val TILE_MIN_H = 948f

/** How far a short brick widens its row (the blocks keep their shapes within a quarter); past it, bands. */
private const val MAX_WIDEN = 1.25f

private const val GAP = 20f
private const val CENTRE_TOP_H = 404f

/** The most the text grows over the mockup (a fifth): the blocks keep their mockup layout, only the type is larger. */
private const val MAX_TEXT_BOOST = 1.2f

/** The low places' share of the height the brick has over the home's row (owner 2026-12-10: the tall ones had it all). */
private const val LOW_SHARE = 0.5f

/** The brick's frame: [scale] of a mockup px (× [K] dp), [widthPx] × [heightPx] mockup px of rows. */
internal data class TileFrame(val scale: Float, val heightPx: Float, val widthPx: Float = TILE_W) {
    /** Each side column, widened with the row (the home's [SIDE_COLUMN] at [TILE_W]). */
    val sideColumnPx: Float get() = SIDE_COLUMN * widthPx / TILE_W
}

/**
 * The frame for a [wDp] × [hDp] brick: by width, the rows taking the whole height. An area shorter than the
 * home's row ([TILE_MIN_H]) scales by height instead, never squeezing the blocks, and widens the row to the
 * brick's width (owner 2026-12-09: no bands, as «Две энергии»), every column alike, up to [MAX_WIDEN].
 */
internal fun graphiteTileFrame(wDp: Float, hDp: Float): TileFrame {
    if (wDp <= 0f || hDp <= 0f) return TileFrame(0f, TILE_MIN_H)
    val sw = wDp / (TILE_W * K)
    val sh = hDp / (TILE_MIN_H * K)
    if (sh < sw) return TileFrame(sh, TILE_MIN_H, (wDp / sh / K).coerceAtMost(TILE_W * MAX_WIDEN))
    return TileFrame(sw, hDp / sw / K)
}

/**
 * How much larger the text is in rows [heightPx] tall: with the author's side rail (5.0.0) the brick is narrower and
 * taller than the home's row, the frame scales by width and the blocks had empty space (owner 2026-12-12). The text
 * grows with the extra height, every block alike so the type stays consistent, up to [MAX_TEXT_BOOST]; never below 1.
 */
internal fun textBoost(heightPx: Float): Float = (heightPx / TILE_MIN_H).coerceIn(1f, MAX_TEXT_BOOST)

/**
 * The height of [slot] in rows [heightPx] tall: the home's grid at its own height; above it the low places take
 * [LOW_SHARE] of the extra and the tall ones the rest (owner 2026-12-10). Below it nothing changes (the frame scales).
 */
internal fun slotHeight(slot: GrSlot, heightPx: Float, pm: Boolean): Float {
    val centre = slot.column == 1
    val extra = (heightPx - TILE_MIN_H).coerceAtLeast(0f) * LOW_SHARE
    val low = (if (centre) CENTRE_TOP_H else bottomCardHeight(pm)) + extra
    return if (slot.tall) heightPx - GAP - low else low
}

/**
 * The weather face at [slot]: as the place is on the Graphite home (its width at [TILE_W]), so a widened row never
 * turns the full face into the one-row one (whose condition line is cut).
 */
internal fun weatherArrangement(slot: GrSlot, heightPx: Float, pm: Boolean): WxArrangement {
    val homeWidth = if (slot.column == 1) TILE_W - 2 * (SIDE_COLUMN + GAP) else SIDE_COLUMN
    return graphiteArrangement(homeWidth, slotHeight(slot, heightPx, pm))
}

/** How a block is drawn in a place: its [compact] look, and the [extra] mockup px it spreads (LocalMockupExtra). */
internal data class SlotFit(val compact: Boolean, val extra: Float)

/**
 * The look of [block] at [slot]: measured against the place the block has on the Graphite home. Range and player
 * take their compact look (the home's, with the PM2.5 line) when shorter than their own place; the current trip its
 * tall one from 366 up; the extra is never negative.
 */
internal fun slotFit(block: GrBlock, slot: GrSlot, heightPx: Float, pm: Boolean): SlotFit {
    val h = slotHeight(slot, heightPx, pm)
    return when (block) {
        GrBlock.RANGE, GrBlock.MEDIA -> {
            val compact = pm || h < slotHeight(GrSlot.LEFT_TOP, TILE_MIN_H, pm = false)
            SlotFit(compact, (h - slotHeight(GrSlot.LEFT_TOP, TILE_MIN_H, pm = compact)).coerceAtLeast(0f))
        }
        GrBlock.ENERGY -> SlotFit(false, (h - slotHeight(GrSlot.CENTRE_BOTTOM, TILE_MIN_H, pm = false)).coerceAtLeast(0f))
        GrBlock.TRIP -> SlotFit(h < bottomCardHeight(true), 0f)
        GrBlock.CLIMATE, GrBlock.GALLERY, GrBlock.WEATHER -> SlotFit(false, 0f)
    }
}

/**
 * «Graphite» (owner 2026-12-09): the Graphite home's six cards as one whole-page brick, without the home's top bar.
 * Which block stands where is the brick's own choice ([GraphiteTile], set in its panel); the look — scheme, font,
 * material, relief, edges — is the Graphite one from Settings › Внешний вид, as on the home. The weather block does
 * not fetch: BricksHome runs the one fetch loop (hasWeatherBrick).
 */
@Composable
internal fun GraphiteBrick(
    instance: BrickInstance,
    deps: BrickDeps,
    dash: DashboardViewModel = hiltViewModel(),
    rng: HomeRangeViewModel = hiltViewModel(),
    vm: GraphiteViewModel = hiltViewModel(),
) {
    val data by rememberHomeData(dash, rng)
    val tile = remember(instance.settings.extra) { GraphiteTile.read(instance.settings.extra) }
    val period by vm.period.collectAsStateWithLifecycle()
    val energy by vm.energy.collectAsStateWithLifecycle()
    val trip by vm.trip.collectAsStateWithLifecycle()
    val pm25 by deps.pm25.collectAsStateWithLifecycle(null)
    val tankL by rng.tankL.collectAsStateWithLifecycle()
    val tankCurve by rng.tankCurve.collectAsStateWithLifecycle()
    val lang = rememberGrLang()
    // The week chart's day labels are built in the view model, in this language.
    LaunchedEffect(lang) { vm.setLang(lang) }
    val pmSeen by AirTrackSettings.sensorSeen.collectAsStateWithLifecycle()
    val pmSides = remember(pm25, lang, pmSeen) { pm25Sides(pm25, lang, pmSeen) }
    val pm = pmSides != null
    val hasFuelTank = data.fuelPercent != null || tankL != null

    CompositionLocalProvider(
        LocalGr provides SkinState.grPalette,
        LocalGrLook provides AppLook.look,
        LocalGrLang provides lang,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val frame = graphiteTileFrame(maxWidth.value, maxHeight.value)
            val base = LocalDensity.current

            @Composable
            fun Block(slot: GrSlot, modifier: Modifier) {
                val block = tile[slot]
                val fit = slotFit(block, slot, frame.heightPx, pm)
                CompositionLocalProvider(LocalMockupExtra provides fit.extra) {
                    when (block) {
                        GrBlock.RANGE -> RangeCard(data, tankL, compact = fit.compact, modifier = modifier, tankCurve = tankCurve)
                        GrBlock.MEDIA -> MediaCard(deps.music, deps.controls, compact = fit.compact, modifier)
                        GrBlock.ENERGY -> EnergyCard(energy, period, vm::select, hasFuelTank, modifier)
                        GrBlock.CLIMATE -> TempsCard(data, pmSides, modifier)
                        GrBlock.GALLERY -> GalleryCard(modifier)
                        GrBlock.WEATHER ->
                            GraphiteWeatherCard(modifier, fetch = false, arrangement = weatherArrangement(slot, frame.heightPx, pm))
                        GrBlock.TRIP -> TripCard(trip, hasFuelTank, tall = !fit.compact, modifier)
                    }
                }
            }

            CompositionLocalProvider(LocalDensity provides Density(base.density * frame.scale, textBoost(frame.heightPx))) {
                Row(Modifier.size(px(frame.widthPx), px(frame.heightPx)), horizontalArrangement = Arrangement.spacedBy(px(GAP))) {
                    for (column in 0..2) {
                        val width = if (column == 1) Modifier.weight(1f) else Modifier.width(px(frame.sideColumnPx))
                        Column(width.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(px(GAP))) {
                            for (slot in listOf(GrSlot.TOP_ROW[column], GrSlot.BOTTOM_ROW[column])) {
                                val place = if (slot.tall) {
                                    Modifier.fillMaxWidth().weight(1f)
                                } else {
                                    Modifier.fillMaxWidth().height(px(slotHeight(slot, frame.heightPx, pm)))
                                }
                                Block(slot, place)
                            }
                        }
                    }
                }
            }
        }
    }
}
