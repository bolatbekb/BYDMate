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
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.ClimateKey
import com.bydmate.bricks.ClimateKeysChoice

/**
 * The settings of «Климат: кнопки»: every key as a toggle (shown ones in the accent; the last one stays) and why
 * the small sizes appear: 1×1 with one key, 2×1 with two. Writes `extra["keys"]` ([ClimateKeysChoice]).
 */
internal fun LazyListScope.climateKeysItems(instance: BrickInstance, size: BrickSize, onChange: (BrickSettings) -> Unit) {
    item(key = "ckKeys") { ClimateKeysPick(instance, ClimateKeysChoice.capacity(size), onChange) }
    item(key = "ckNote") { RowNote(stringResource(R.string.bricks_climate_keys_pick_note)) }
}

@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun ClimateKeysPick(instance: BrickInstance, capacity: Int, onChange: (BrickSettings) -> Unit) {
    val s = instance.settings
    val shown = ClimateKeysChoice.read(s.extra)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.bricks_climate_keys_pick))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (key in ClimateKeysChoice.OFFERED) {
                EditTextKey(stringResource(pickRes(key)), accent = key in shown) {
                    onChange(s.copy(extra = ClimateKeysChoice.toggle(s.extra, key, capacity)))
                }
            }
        }
    }
}

@StringRes
private fun pickRes(key: ClimateKey): Int = when (key) {
    ClimateKey.STEERING_HEAT -> R.string.bricks_climate_pick_steering
    ClimateKey.SEAT_HEAT_DRIVER -> R.string.bricks_climate_pick_heat_driver
    ClimateKey.SEAT_VENT_DRIVER -> R.string.bricks_climate_pick_vent_driver
    ClimateKey.SEAT_HEAT_PASSENGER -> R.string.bricks_climate_pick_heat_passenger
    ClimateKey.SEAT_VENT_PASSENGER -> R.string.bricks_climate_pick_vent_passenger
    ClimateKey.SEAT_HEAT_REAR_LEFT -> R.string.bricks_climate_pick_heat_rear_left
    ClimateKey.SEAT_HEAT_REAR_RIGHT -> R.string.bricks_climate_pick_heat_rear_right
}
