package com.bydmate.app.fork.range

import android.content.SharedPreferences

/** Serialises a [ConsumptionModel] to one string, tolerant on read (mirrors GraphiteWarm). */
object ConsumptionCodec {
    private fun f(v: Double?): String = v?.toString() ?: ""
    private fun d(s: String): Double? = s.takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.takeIf { it.isFinite() }

    fun encode(m: ConsumptionModel): String =
        listOf(
            f(m.kwhPerKm), f(m.lPerKm), m.evKmSeen.toString(), m.iceKmSeen.toString(), f(m.lPerKmB), m.iceKmSeenB.toString(),
            f(m.engineShare50),
        ).joinToString(";")

    fun decode(raw: String?): ConsumptionModel {
        val p = raw.orEmpty().split(";")
        if (p.size < 4) return ConsumptionModel()
        return ConsumptionModel(
            kwhPerKm = d(p[0]),
            lPerKm = d(p[1]),
            evKmSeen = d(p[2]) ?: 0.0,
            iceKmSeen = d(p[3]) ?: 0.0,
            // Variant B came later: a four-field string from an older version reads as B unknown.
            lPerKmB = p.getOrNull(4)?.let(::d),
            iceKmSeenB = p.getOrNull(5)?.let(::d) ?: 0.0,
            // the engine share came with variant C's fix: an older string reads as unknown
            engineShare50 = p.getOrNull(6)?.let(::d),
        )
    }
}

/** Thin prefs wrapper (untested glue, like GraphiteWarm): the raw model (both variants) survives a restart. */
class ConsumptionStore(private val prefs: SharedPreferences, private val key: String = KEY) {
    var model: ConsumptionModel
        get() = ConsumptionCodec.decode(prefs.getString(key, null))
        set(value) { prefs.edit().putString(key, ConsumptionCodec.encode(value)).apply() }

    companion object {
        const val KEY = "range_est"

        /** The prefs file the home's view model keeps the model in. */
        const val PREFS = "bydmate_home"
    }
}
