package com.bydmate.bricks

/**
 * The pills in the middle of the «Моя панель» status line (owner 2026-12-15): temperatures, PM2.5, the battery and
 * the tank, the honest range, the head unit's CPU and RAM. At most [MAX_STATUS_PILLS] are on — more would not fit beside the date and the chips.
 */
/** [SYSTEM] — the head unit's CPU and RAM load (owner 2026-12-20). */
enum class StatusPill(val id: String) { TEMPS("temps"), PM25("pm25"), ENERGY("energy"), RANGE("range"), SYSTEM("system") }

/** What the «ВВБ / Бак» pill shows: the level, what is left, what fits to full (kWh and litres), or that in %. */
enum class EnergyShow(val id: String) { LEVEL("level"), REMAIN("remain"), TO_FULL("toFull"), TO_FULL_PCT("toFullPct") }

const val MAX_STATUS_PILLS = 2

object StatusPills {
    /** The stored list ("temps,range"): known pills in their order, no repeats, at most [MAX_STATUS_PILLS]. */
    fun decode(raw: String?): List<StatusPill> =
        raw.orEmpty().split(',').mapNotNull { id -> StatusPill.entries.firstOrNull { it.id == id.trim() } }
            .distinct().take(MAX_STATUS_PILLS)

    fun encode(pills: List<StatusPill>): String = pills.joinToString(",") { it.id }

    /** [pill] off when on; on (last) when there is room; else nothing changes. */
    fun toggle(pills: List<StatusPill>, pill: StatusPill): List<StatusPill> = when {
        pill in pills -> pills - pill
        pills.size < MAX_STATUS_PILLS -> pills + pill
        else -> pills
    }

    fun energyShow(raw: String?): EnergyShow = EnergyShow.entries.firstOrNull { it.id == raw } ?: EnergyShow.LEVEL

    /** The battery's and the tank's metric keys for [show]; the tank only on a PHEV. */
    fun energyKeys(show: EnergyShow, isPhev: Boolean): Pair<String, String?> {
        val (bat, tank) = when (show) {
            EnergyShow.LEVEL, EnergyShow.TO_FULL_PCT -> "bat.soc" to "phev.fuel"
            EnergyShow.REMAIN -> "bat.remain" to "phev.fuelLitres"
            EnergyShow.TO_FULL -> "bat.toFull" to "phev.fuelToFull"
        }
        return bat to tank.takeIf { isPhev }
    }

    /** The car values the [pills] read (PM2.5 has its own source, not a metric). */
    fun keys(pills: List<StatusPill>, show: EnergyShow, isPhev: Boolean): Set<String> = pills.flatMapTo(linkedSetOf()) {
        when (it) {
            StatusPill.TEMPS -> listOf(TEMP_IN, TEMP_OUT)
            StatusPill.PM25, StatusPill.SYSTEM -> emptyList()
            StatusPill.ENERGY -> energyKeys(show, isPhev).toList().filterNotNull()
            StatusPill.RANGE -> listOf(RANGE)
        }
    }

    const val TEMP_IN = "climate.inside"
    const val TEMP_OUT = "climate.outside"

    /** The honest forecast, the same number as the «Запас хода» tile (PHEV: battery and tank together). */
    const val RANGE = "range.real"
}
