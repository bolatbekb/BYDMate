package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.BrickDeps
import com.bydmate.app.ui.home.bricks.BrickHost
import com.bydmate.app.ui.home.bricks.LocalBrickEditing
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.home.bricks.brickTitleRes
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.label
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickPage
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.Catalog
import com.bydmate.bricks.CatalogEntry
import com.bydmate.bricks.CatalogGroup
import com.bydmate.bricks.CellRect
import com.bydmate.bricks.Grid
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.STANDARD_DESIGN

/** The live preview's place in a catalog row. */
private val PREVIEW_W = 240.dp
private val PREVIEW_H = 120.dp

/** What the home round the grid takes from the screen (status line or bar, tabs, edges), for the preview's cells. */
private const val CHROME_W_DP = 32f
private const val CHROME_H_DP = 200f
private const val MIN_CELL_DP = 40f

/**
 * The catalog (ruling 15): [types] under their group headers, each with a live preview (the brick
 * drawn at the chosen size, scaled to the row; [values] from the page on screen, «—» for the rest),
 * the type's size chips («3×2») under its name and «＋ Добавить». For a gap ([area] not null) only the sizes that fit the gap are on;
 * else only the sizes [Grid.firstFree] finds room for on [page]. The largest size on is chosen first.
 */
@Composable
@Suppress("LongParameterList") // the list, where it goes, the page's values and the home's parts, two callbacks
internal fun CatalogSheet(
    types: List<CatalogEntry>,
    area: CellRect?,
    page: BrickPage,
    values: Map<String, MetricValue?>,
    deps: BrickDeps,
    onPick: (typeId: String, size: BrickSize) -> Unit,
    onClose: () -> Unit,
) {
    val p = SkinState.palette
    val chosen = remember { mutableStateMapOf<String, BrickSize>() }
    val groups = remember(types) { types.groupBy { it.type.group }.toSortedMap(compareBy { it.ordinal }) }
    val room = remember(types, area, page) { types.associate { it.type.id to Catalog.roomSizes(it.type, area, page) } }
    val conf = LocalConfiguration.current
    val cell = remember(conf.screenWidthDp, conf.screenHeightDp) {
        maxOf(MIN_CELL_DP, (conf.screenWidthDp - CHROME_W_DP) / Grid.COLS) to
            maxOf(MIN_CELL_DP, (conf.screenHeightDp - CHROME_H_DP) / Grid.ROWS)
    }
    EditScrim(onClose) {
        Card(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.62f).fillMaxHeight(0.92f)
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            shape = LocalBrickSkin.current.card,
            colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
        ) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.bricks_catalog_title),
                        style = brickText(p.textPrimary, FontWeight.Bold).copy(fontSize = 24.sp),
                        modifier = Modifier.weight(1f),
                    )
                    EditTextKey(stringResource(R.string.bricks_edit_cancel), onClick = onClose)
                }
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f).padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for ((group, entries) in groups) {
                        item(key = "h-${group.name}") {
                            Text(
                                stringResource(groupTitle(group)),
                                style = brickText(p.textMuted, FontWeight.SemiBold).copy(fontSize = 18.sp),
                                modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                            )
                        }
                        items(entries, key = { it.type.id }) { e ->
                            val on = room[e.type.id].orEmpty()
                            val size = chosen[e.type.id]?.takeIf { it in on } ?: on.maxByOrNull { it.w * it.h }
                            CatalogRow(
                                entry = e, on = on, size = size, values = values, deps = deps, cell = cell,
                                onSize = { chosen[e.type.id] = it },
                                onPick = { if (size != null) onPick(e.type.id, size) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One type: the preview, its name with the type's size chips under it (a [FlowRow]; a size without room
 * is faint) and «＋ Добавить»; with no size on, all of it faint.
 */
@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
@Suppress("LongParameterList") // the entry, its sizes and the chosen one, what the preview draws with, two callbacks
private fun CatalogRow(
    entry: CatalogEntry,
    on: List<BrickSize>,
    size: BrickSize?,
    values: Map<String, MetricValue?>,
    deps: BrickDeps,
    cell: Pair<Float, Float>,
    onSize: (BrickSize) -> Unit,
    onPick: () -> Unit,
) {
    val p = SkinState.palette
    Row(
        Modifier.fillMaxWidth().alpha(if (size == null) EDIT_OFF_ALPHA else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(PREVIEW_W, PREVIEW_H), contentAlignment = Alignment.Center) {
            val shown = size ?: entry.type.sizes.first()
            Preview(entry.type.id, shown, values, deps, cell)
            // The preview's own keys (player, buttons) take no taps here: a tap adds the brick.
            Box(
                Modifier.matchParentSize().clickable(
                    remember { MutableInteractionSource() },
                    indication = null,
                    enabled = size != null,
                    onClick = onPick,
                ),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(brickTitleRes(entry.type.id)),
                style = brickText(p.textPrimary, FontWeight.SemiBold).copy(fontSize = 20.sp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (s in entry.type.sizes) {
                    EditTextKey(s.label, accent = s == size, enabled = s in on) { onSize(s) }
                }
            }
        }
        EditTextKey(stringResource(R.string.bricks_edit_add), accent = true, enabled = size != null, onClick = onPick)
    }
}

/** The brick at [size] on cells of [cell] (w to h, dp), scaled down to fit the preview's place. */
@Composable
private fun Preview(
    typeId: String,
    size: BrickSize,
    values: Map<String, MetricValue?>,
    deps: BrickDeps,
    cell: Pair<Float, Float>,
) {
    val rect = CellRect(0, 0, size.w, size.h)
    val instance = remember(typeId, size) {
        BrickInstance("catalog-$typeId", typeId, STANDARD_DESIGN, rect, BrickSettings())
    }
    val w = size.w * cell.first
    val h = size.h * cell.second
    val scale = minOf(PREVIEW_W.value / w, PREVIEW_H.value / h)
    Box(
        Modifier.requiredSize(w.dp, h.dp).graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    ) {
        CompositionLocalProvider(LocalBrickEditing provides true) { BrickHost(instance, values, rect, deps) }
    }
}

private fun groupTitle(g: CatalogGroup): Int = when (g) {
    CatalogGroup.ENERGY -> R.string.bricks_cat_energy
    CatalogGroup.PHEV -> R.string.bricks_title_phev
    CatalogGroup.CLIMATE -> R.string.bricks_cat_climate
    CatalogGroup.CAR -> R.string.bricks_cat_car
    CatalogGroup.TRIPS -> R.string.bricks_cat_trips
    CatalogGroup.INFO -> R.string.bricks_cat_info
    CatalogGroup.MEDIA -> R.string.bricks_cat_media
    CatalogGroup.BUTTONS -> R.string.bricks_cat_buttons
    CatalogGroup.SINGLE -> R.string.bricks_cat_single
}
