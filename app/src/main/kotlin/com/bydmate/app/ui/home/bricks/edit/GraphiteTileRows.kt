package com.bydmate.app.ui.home.bricks.edit

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.GrBlock
import com.bydmate.bricks.GrSlot
import com.bydmate.bricks.GraphiteTile

/**
 * The settings of a «Graphite» brick: its six places by row, each with the blocks of its group as keys (the shown
 * one in the accent). A block shown in another place swaps with this one; the low places offer all four of their
 * blocks, so the hidden one replaces. Writes `extra["grTall"]` and `extra["grLow"]` ([GraphiteTile]).
 */
internal fun LazyListScope.graphiteTileItems(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    item(key = "grTop") { GraphiteRow(R.string.bricks_gr_row_top, GrSlot.TOP_ROW, instance, onChange) }
    item(key = "grBottom") { GraphiteRow(R.string.bricks_gr_row_bottom, GrSlot.BOTTOM_ROW, instance, onChange) }
    item(key = "grNote") { RowNote(stringResource(R.string.bricks_gr_swap_note)) }
}

@Composable
private fun GraphiteRow(@StringRes title: Int, slots: List<GrSlot>, instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    val s = instance.settings
    val tile = GraphiteTile.read(s.extra)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(title))
        for (slot in slots) GraphitePlace(slot, tile) { block -> onChange(s.copy(extra = tile.choose(slot, block).write(s.extra))) }
    }
}

@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun GraphitePlace(slot: GrSlot, tile: GraphiteTile, onPick: (GrBlock) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RowLabel(stringResource(columnRes(slot.column)), muted = true)
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (block in if (slot.tall) GrBlock.TALL else GrBlock.LOW) {
                EditTextKey(stringResource(blockRes(block)), accent = tile[slot] == block) { onPick(block) }
            }
        }
    }
}

@StringRes
private fun columnRes(column: Int): Int = when (column) {
    0 -> R.string.bricks_gr_left
    1 -> R.string.bricks_gr_centre
    else -> R.string.bricks_gr_right
}

@StringRes
private fun blockRes(block: GrBlock): Int = when (block) {
    GrBlock.RANGE -> R.string.bricks_gr_block_range
    GrBlock.ENERGY -> R.string.bricks_gr_block_trips
    GrBlock.MEDIA -> R.string.bricks_gr_block_player
    GrBlock.CLIMATE -> R.string.bricks_gr_block_climate
    GrBlock.GALLERY -> R.string.bricks_gr_block_gallery
    GrBlock.WEATHER -> R.string.bricks_gr_block_weather
    GrBlock.TRIP -> R.string.bricks_gr_block_trip
}
