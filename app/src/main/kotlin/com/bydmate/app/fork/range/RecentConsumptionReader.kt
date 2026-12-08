package com.bydmate.app.fork.range

import com.bydmate.app.data.autoservice.SentinelDecoder
import com.bydmate.app.data.vehicle.BatchReadItem
import com.bydmate.app.fork.fidprobe.Resolution

/** Недавний средний расход, который машина считает сама (за последние ~50 км): электро кВт·ч/100 и бензин л/100. */
data class RecentConsumption(val electricKwh100: Double?, val fuelL100: Double?) {
    companion object {
        val NONE = RecentConsumption(null, null)
    }
}

interface RecentConsumptionReader {
    /** Поля = null, если сигнал не разрешён на этой машине, чтение не удалось или значение вне envelope. */
    suspend fun read(): RecentConsumption
}

/**
 * Читает float-значения недавнего расхода по адресам, выбранным фронтир-резолвером ([elec] = ELEC_AEC_50KM,
 * [fuel] = FUEL_AEC_50KM). Настоящее значение (например, 30.5 кВт·ч/100), проверенное по собственному envelope
 * кандидата — сентинел/абсурд читается как null. Только getFloat (tx=7), без записи. fork-local.
 */
class HelperRecentConsumptionReader(
    private val readBatch: suspend (List<BatchReadItem>) -> List<Pair<Int, Int>>?,
    private val elec: () -> Resolution,
    private val fuel: () -> Resolution,
) : RecentConsumptionReader {
    override suspend fun read(): RecentConsumption =
        RecentConsumption(electricKwh100 = readFloat(elec()), fuelL100 = readFloat(fuel()))

    private suspend fun readFloat(res: Resolution): Double? {
        val c = (res as? Resolution.Accepted)?.candidate ?: return null
        val reply = readBatch(listOf(BatchReadItem(c.transact, c.device, c.fid))) ?: return null
        val (status, bits) = reply.firstOrNull() ?: return null
        if (status != 0) return null
        val f = SentinelDecoder.parseFloatFromShellInt(bits) ?: return null
        // тот же физический envelope, что и при подборе (f.toInt() in range) — иначе читается как null
        return if (f.toInt() in c.range) f.toDouble() else null
    }
}
