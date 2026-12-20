package com.bydmate.app.fork.automation

import com.bydmate.app.R
import com.bydmate.app.data.remote.DiParsData
import com.bydmate.app.ui.automation.TriggerParamOption

/**
 * «Стоим (P), мин» automation condition (fork): how long the car has stood in Park at a standstill. The author's
 * engine does not re-check a condition during a rule's cooldown or a pause, so a rule such as «turn the DRL off
 * after 10 minutes parked» needs its own minutes counter rather than a one-off event. The first Park-at-rest
 * observation stamps the moment; the value is the minutes since then; any drive, or leaving Park, resets it; a
 * missing gear or speed is no data (null). fork-local, used by [DrlRuleTemplates].
 */
object ParkedFor {
    const val PARAM = "ParkedMin"

    @Volatile private var sinceMs: Long? = null

    /** Minutes parked (gear P, speed 0) since it began; 0 when not parked; null when gear or speed is unknown. */
    @Synchronized
    fun value(data: DiParsData, nowMs: Long): Double? {
        val gear = data.gear ?: return reset().let { null }
        val speed = data.speed ?: return reset().let { null }
        if (gear != GEAR_PARK || speed != 0) return reset().let { 0.0 }
        val start = sinceMs ?: nowMs.also { sinceMs = it }
        return (nowMs - start).coerceAtLeast(0L) / 60_000.0
    }

    internal fun reset() {
        sinceMs = null
    }

    private const val GEAR_PARK = 1
}

/** The «Стоим (P), мин» condition in the automation catalog (one option, appended with a fork line). fork-local. */
val PARKED_TRIGGER_PARAMS: List<TriggerParamOption> = listOf(
    TriggerParamOption(
        ParkedFor.PARAM, "驻车时长", R.string.fork_auto_param_parked_min, R.string.auto_cat_driving, R.string.fork_auto_unit_min,
    ),
)
