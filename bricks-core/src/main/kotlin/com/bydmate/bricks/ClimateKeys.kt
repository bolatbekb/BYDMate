package com.bydmate.bricks

/** The driver keys of «Климат: кнопки» (пробная): steering heat, seat heat and seat ventilation. fork-local. */
enum class ClimateKey { STEERING_HEAT, SEAT_HEAT_DRIVER, SEAT_VENT_DRIVER }

/** The front seats do not report their level count; the key cycles off → 1 → 2 → off. */
const val CLIMATE_SEAT_LEVELS = 2

/**
 * How many levels [key] cycles through. The steering wheel takes the car's own count ([steeringLevelCount]:
 * 0 = no heated wheel, 1 = on/off only (Leopard 5: off ↔ on), 3 or 5; null = the count could not be read,
 * so nothing is ever sent); a seat has
 * [CLIMATE_SEAT_LEVELS].
 */
fun levelsOf(key: ClimateKey, steeringLevelCount: Int?): Int? = when (key) {
    ClimateKey.STEERING_HEAT -> steeringLevelCount?.coerceAtLeast(0)
    ClimateKey.SEAT_HEAT_DRIVER, ClimateKey.SEAT_VENT_DRIVER -> CLIMATE_SEAT_LEVELS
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
