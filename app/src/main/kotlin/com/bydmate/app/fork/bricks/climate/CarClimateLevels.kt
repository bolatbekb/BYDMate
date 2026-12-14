package com.bydmate.app.fork.bricks.climate

import com.bydmate.app.data.car.CarPresetId
import com.bydmate.app.data.car.CarVisualCatalog
import com.bydmate.bricks.CLIMATE_SEAT_LEVELS
import com.bydmate.bricks.CLIMATE_SEAT_LEVELS_L8

/**
 * How many levels the front seat keys cycle: three on a Leopard 8 (any of its model codes in the author's
 * [CarVisualCatalog]), else two; an unknown code keeps two.
 */
internal fun seatLevelsFor(autoType: Int?): Int = if (isLeopard8(autoType)) CLIMATE_SEAT_LEVELS_L8 else CLIMATE_SEAT_LEVELS

/**
 * The wheel's level count: the car's own (from its config); a Leopard 8 whose config reads as on/off only
 * or not at all takes three levels (its owner sets three on the car's screen). No heated wheel (0) stays 0.
 */
internal fun steeringLevelsFor(autoType: Int?, count: Int?): Int? =
    if (isLeopard8(autoType) && (count == null || count == 1)) STEERING_LEVELS_L8 else count

private const val STEERING_LEVELS_L8 = 3

private fun isLeopard8(autoType: Int?): Boolean = CarVisualCatalog.presetForAutoType(autoType) == CarPresetId.LEOPARD_8
