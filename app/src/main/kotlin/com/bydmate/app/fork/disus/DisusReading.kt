package com.bydmate.app.fork.disus

/**
 * The hydraulic suspension (DiSus) state the tile shows — read only (owner 2026-12-19). The fids are the ones the
 * Leopard reports live (recording 2026-12-19): the level 1/2/3, the ultra-high and ultra-low switches (2 = engaged),
 * the adjust process (1 up, 2 down, 3 ready), and the ground clearance and the vehicle height in mm. A sentinel or
 * an out-of-range reading is no data. fork-local.
 */
enum class DisusLevel { ULTRA_LOW, LOW, STANDARD, HIGH, ULTRA_HIGH }

enum class DisusMove { UP, DOWN, NONE }

data class DisusReading(val level: DisusLevel?, val move: DisusMove, val clearanceMm: Int?, val heightMm: Int?)

/** The suspension read fids, in the order [decodeDisus] expects. (device, fid). */
object DisusFids {
    val LEVEL = 1023 to 629145668
    val PROCESS = 1023 to 629145644
    val ULTRA_HIGH = 1001 to 629145878
    val ULTRA_LOW = 1001 to 629145880
    val CLEARANCE = 1001 to 277872946
    val HEIGHT = 1001 to 277872956

    val all: List<Pair<Int, Int>> = listOf(LEVEL, PROCESS, ULTRA_HIGH, ULTRA_LOW, CLEARANCE, HEIGHT)
}

private const val SWITCH_ON = 2
private val CLEARANCE_MM = 100..400
private val HEIGHT_MM = 1500..2300

/** [raw] values in [DisusFids.all] order; null = that read failed or had no value. */
fun decodeDisus(raw: List<Int?>): DisusReading {
    val level = raw.getOrNull(0)
    val ultraHigh = raw.getOrNull(2)
    val ultraLow = raw.getOrNull(3)
    val resolved = when {
        ultraHigh == SWITCH_ON -> DisusLevel.ULTRA_HIGH
        ultraLow == SWITCH_ON -> DisusLevel.ULTRA_LOW
        level == 1 -> DisusLevel.LOW
        level == 2 -> DisusLevel.STANDARD
        level == 3 -> DisusLevel.HIGH
        else -> null
    }
    val move = when (raw.getOrNull(1)) {
        1 -> DisusMove.UP
        2 -> DisusMove.DOWN
        else -> DisusMove.NONE
    }
    return DisusReading(
        level = resolved,
        move = move,
        clearanceMm = raw.getOrNull(4)?.takeIf { it in CLEARANCE_MM },
        heightMm = raw.getOrNull(5)?.takeIf { it in HEIGHT_MM },
    )
}
