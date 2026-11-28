package com.bydmate.app.fork.range

import android.content.SharedPreferences

/** Serialises a [ConsumptionModel] to one string, tolerant on read (mirrors GraphiteWarm). */
object ConsumptionCodec {
    private fun f(v: Double?): String = v?.toString() ?: ""
    private fun d(s: String): Double? = s.takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.takeIf { it.isFinite() }

    fun encode(m: ConsumptionModel): String =
        listOf(f(m.kwhPerKm), f(m.lPerKm), m.evKmSeen.toString(), m.iceKmSeen.toString()).joinToString(";")

    fun decode(raw: String?): ConsumptionModel {
        val p = raw.orEmpty().split(";")
        if (p.size < 4) return ConsumptionModel()
        return ConsumptionModel(
            kwhPerKm = d(p[0]),
            lPerKm = d(p[1]),
            evKmSeen = d(p[2]) ?: 0.0,
            iceKmSeen = d(p[3]) ?: 0.0,
        )
    }
}

/** Thin prefs wrapper (untested glue, like GraphiteWarm): the model survives a restart. */
class ConsumptionStore(private val prefs: SharedPreferences, private val key: String = KEY) {
    var model: ConsumptionModel
        get() = ConsumptionCodec.decode(prefs.getString(key, null))
        set(value) { prefs.edit().putString(key, ConsumptionCodec.encode(value)).apply() }

    companion object {
        const val KEY = "range_est"
    }
}
