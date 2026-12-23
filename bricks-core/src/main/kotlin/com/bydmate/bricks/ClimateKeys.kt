package com.bydmate.bricks

/**
 * The keys of «Климат: кнопки» (пробная): steering heat, then the driver's and the passenger's seat heat and
 * seat ventilation. Order is the left-to-right row order (wheel, driver pair, passenger pair). fork-local.
 */
enum class ClimateKey {
    STEERING_HEAT,
    SEAT_HEAT_DRIVER, SEAT_VENT_DRIVER,
    SEAT_HEAT_PASSENGER, SEAT_VENT_PASSENGER,
    SEAT_HEAT_REAR_LEFT, SEAT_HEAT_REAR_RIGHT,
}

/** True for the two passenger seat keys (used to draw the driver/passenger mark and read the passenger fids). */
val ClimateKey.isPassenger: Boolean get() = this == ClimateKey.SEAT_HEAT_PASSENGER || this == ClimateKey.SEAT_VENT_PASSENGER

/** The rear seat heat keys (read/written through RearSeatHeat, not the front-seat fids). */
val ClimateKey.isRear: Boolean get() = this == ClimateKey.SEAT_HEAT_REAR_LEFT || this == ClimateKey.SEAT_HEAT_REAR_RIGHT

/** The front seats do not report their level count; the key cycles off → 1 → 2 → off. */
const val CLIMATE_SEAT_LEVELS = 2

/** Rear seat heating (#327): off → 1 → 2 → off. */
const val CLIMATE_REAR_SEAT_LEVELS = 2

/** Leopard 8 front seats: three levels of heat and of ventilation (its owner's finding), off → 1 → 2 → 3 → off. */
const val CLIMATE_SEAT_LEVELS_L8 = 3

/**
 * How many levels [key] cycles through. The steering wheel takes the car's own count ([steeringLevelCount]:
 * 0 = no heated wheel, 1 = on/off only (Leopard 5: off ↔ on), 3 or 5; null = the count could not be read,
 * so nothing is ever sent); a seat has [seatLevels] ([CLIMATE_SEAT_LEVELS], a Leopard 8 [CLIMATE_SEAT_LEVELS_L8]).
 */
fun levelsOf(key: ClimateKey, steeringLevelCount: Int?, seatLevels: Int = CLIMATE_SEAT_LEVELS): Int? = when (key) {
    ClimateKey.STEERING_HEAT -> steeringLevelCount?.coerceAtLeast(0)
    ClimateKey.SEAT_HEAT_DRIVER, ClimateKey.SEAT_VENT_DRIVER,
    ClimateKey.SEAT_HEAT_PASSENGER, ClimateKey.SEAT_VENT_PASSENGER -> seatLevels
    ClimateKey.SEAT_HEAT_REAR_LEFT, ClimateKey.SEAT_HEAT_REAR_RIGHT -> CLIMATE_REAR_SEAT_LEVELS
}

/**
 * The level one tap asks for: the next one round the circle, off after the top. A level above the circle
 * (3 set on the car's own screen for a 2-level seat key) turns off. Null — send nothing — when the
 * current level or the count is unknown, the key has no levels (not equipped), or the reading is negative.
 */
fun nextLevel(current: Int?, levels: Int?): Int? = when {
    current == null || levels == null || levels <= 0 || current < 0 -> null
    current >= levels -> 0
    else -> current + 1
}
