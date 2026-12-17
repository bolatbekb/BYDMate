package com.bydmate.app.ui.graphite

import androidx.compose.ui.graphics.Color
import com.bydmate.app.data.autoservice.Pm25
import kotlin.math.roundToInt

/* The battery and air readings as the cards print them: PM2.5 grades, SOH, voltage, insulation. */

/**
 * The US AQI grades of PM2.5 by the 24-hour concentration in µg/m³ (EPA 2024): 0–9.0 good, 9.1–35.4 moderate,
 * 35.5–55.4 unhealthy for sensitive groups, 55.5–125.4 unhealthy, 125.5–225.4 very unhealthy, 225.5+ hazardous.
 * The sensor gives whole µg/m³, so the bounds are 9 / 35 / 55 / 125 / 225 inclusive.
 */
enum class AqiGrade(val upTo: Int) {
    GOOD(9), MODERATE(35), SENSITIVE(55), UNHEALTHY(125), VERY_UNHEALTHY(225), HAZARDOUS(Int.MAX_VALUE);

    companion object {
        fun of(ugm3: Int): AqiGrade = entries.first { ugm3 <= it.upTo }
    }
}

/**
 * The grade's colour, in the AQI order green · yellow · orange · red · purple · maroon: bright on the dark
 * schemes, a darker step on the light ones; each reads on its card at 4.5:1 and up (GraphiteRulesTest).
 */
fun aqiColor(grade: AqiGrade, light: Boolean): Color = Color(
    if (light) {
        when (grade) {
            AqiGrade.GOOD -> 0xFF1D7A3E
            AqiGrade.MODERATE -> 0xFF8A6100
            AqiGrade.SENSITIVE -> 0xFFB24A00
            AqiGrade.UNHEALTHY -> 0xFFC62828
            AqiGrade.VERY_UNHEALTHY -> 0xFF7B3FA0
            AqiGrade.HAZARDOUS -> 0xFF8E1F45
        }
    } else {
        when (grade) {
            AqiGrade.GOOD -> 0xFF6FD08C
            AqiGrade.MODERATE -> 0xFFF2C94C
            AqiGrade.SENSITIVE -> 0xFFF2994A
            AqiGrade.UNHEALTHY -> 0xFFF0605D
            AqiGrade.VERY_UNHEALTHY -> 0xFFBE8CE6
            AqiGrade.HAZARDOUS -> 0xFFD9788F
        }
    },
)

/** The word of a PM2.5 reading in µg/m³ and its grade. */
internal fun pm25Quality(ugm3: Int, lang: GrLang = GrLang.RU): Pair<String, AqiGrade> {
    val grade = AqiGrade.of(ugm3)
    return lang.words.pm25[grade.ordinal] to grade
}

/** A side of the PM2.5 line: a value with its word and grade, or «—» (value, quality and grade null). */
internal data class Pm25Side(val label: String, val value: Int?, val quality: String?, val grade: AqiGrade?)

/** Which side of the car a PM2.5 value is from. */
internal enum class PmSide { CABIN, OUTSIDE }

/**
 * The PM2.5 sides to show, cabin first, each with its µg/m³ or null for «—». A side the sensor serves (SDK level
 * 1..6) shows its value; a failed or empty read shows «—» on both sides — but only on a car whose sensor has answered
 * before ([sensorSeen]); a car without one gets null (nothing shown). The level only says "the side is there": the
 * grade is [AqiGrade] by µg/m³. No old reading is ever used.
 */
internal fun pm25SideValues(pm: Pm25?, sensorSeen: Boolean): List<Pair<PmSide, Int?>>? {
    val sides = if (pm == null) {
        emptyList()
    } else {
        listOfNotNull(
            if (pm.levelIn in SENSOR_LEVELS) PmSide.CABIN to pm.inside else null,
            if (pm.levelOut in SENSOR_LEVELS) PmSide.OUTSIDE to pm.outside else null,
        )
    }
    return when {
        sides.any { it.second != null } -> sides
        sensorSeen -> sides.ifEmpty { listOf(PmSide.CABIN to null, PmSide.OUTSIDE to null) }
        else -> null
    }
}

/** The Graphite PM2.5 line's sides (see [pm25SideValues]) with the words of [lang]. */
internal fun pm25Sides(pm: Pm25?, lang: GrLang = GrLang.RU, sensorSeen: Boolean = false): List<Pm25Side>? =
    pm25SideValues(pm, sensorSeen)?.map { (side, v) ->
        pm25Side(if (side == PmSide.CABIN) lang.words.cabin else lang.words.outside, v, lang)
    }

private val SENSOR_LEVELS = 1..6

private fun pm25Side(label: String, value: Int?, lang: GrLang): Pm25Side {
    if (value == null) return Pm25Side(label, null, null, null)
    val (word, grade) = pm25Quality(value, lang)
    return Pm25Side(label, value, word, grade)
}

internal fun sohText(soh: Float): String = "${soh.roundToInt()} %"

internal fun voltageText(volts: Double, lang: GrLang = GrLang.RU): String = grDec(volts, lang = lang)

/** From 1 000 kΩ (1 МОм) up, «12,8 МОм» — insulation normally reads 12–13 МОм; below that «500 кОм» for a degraded reading. */
internal fun insulationText(kohm: Int, lang: GrLang = GrLang.RU): String =
    if (kohm >= 1_000) grDec(kohm / 1000.0, lang = lang) + " " + lang.words.mohm else grInt(kohm, lang) + " " + lang.words.kohm
