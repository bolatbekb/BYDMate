package com.bydmate.app.fork.fidprobe

import com.bydmate.app.data.nativestack.FidProbe
import com.bydmate.app.data.nativestack.FidProbeRequest
import com.bydmate.app.data.nativestack.VehicleKind

/**
 * fork: движок разрешения фронтирных сигналов. Для каждого сигнала идёт по кандидатам в порядке
 * «закреплённые за моделью → остальные», пропуская те, что не подходят типу машины, и пробует через [FidProbe].
 * Первый прошедший [FrontierJudge] кандидат побеждает; для important-сигналов нужно несколько согласованных
 * (все прошедшие) чтений подряд — страховка от «мигающего» мусорного fid. Никто не прошёл → [Resolution.Unsupported].
 *
 * Если ВСЕ чтения вернули null (демон/транспорт мёртв), исход ненадёжен: [Outcome.transportDead] = true, и
 * вызывающий ([FrontierResolverManager]) НЕ кэширует результат и держит сигналы в [Resolution.Pending].
 */
class FrontierResolver(private val specs: List<FrontierSignalSpec> = FrontierRegistry.specs) {

    data class Outcome(val resolved: Map<FrontierSignal, Resolution>, val transportDead: Boolean)

    suspend fun resolve(
        kind: VehicleKind,
        autoType: Int?,
        probe: FidProbe,
        confirmRounds: Int = DEFAULT_CONFIRM_ROUNDS,
    ): Outcome {
        var anyRead = false
        var anyWord = false

        suspend fun readWord(c: FidCandidate): Int? {
            anyRead = true
            val word = probe.read(listOf(FidProbeRequest(c.device, c.fid, c.transact))).firstOrNull()
            if (word != null) anyWord = true
            return word
        }

        val resolved = LinkedHashMap<FrontierSignal, Resolution>()
        for (spec in specs) {
            resolved[spec.id] = resolveOne(spec, kind, autoType, confirmRounds, ::readWord)
        }
        return Outcome(resolved, transportDead = anyRead && !anyWord)
    }

    private suspend fun resolveOne(
        spec: FrontierSignalSpec,
        kind: VehicleKind,
        autoType: Int?,
        confirmRounds: Int,
        readWord: suspend (FidCandidate) -> Int?,
    ): Resolution {
        val ordered = orderCandidates(spec.candidates, autoType).filter { eligible(it, kind) }
        for (c in ordered) {
            val rounds = if (spec.important) maxOf(1, confirmRounds) else 1
            var pass = true
            for (i in 0 until rounds) {
                if (FrontierJudge.judge(c, readWord(c)) !is FrontierJudge.JudgeResult.Pass) {
                    pass = false
                    break
                }
            }
            if (pass) return Resolution.Accepted(c, confirmed = spec.important)
        }
        return Resolution.Unsupported
    }

    /** Закреплённые за данным AutoType кандидаты идут первыми (порядок внутри групп сохраняется). */
    private fun orderCandidates(candidates: List<FidCandidate>, autoType: Int?): List<FidCandidate> {
        if (autoType == null) return candidates
        val (pinned, rest) = candidates.partition { autoType in it.pinnedFor }
        return pinned + rest
    }

    /**
     * Кандидат подходит, если не требует типа, либо тип совпадает, либо тип ещё UNKNOWN (не прячем на старте,
     * пока тип не подтверждён). Пропускаем только при однозначном противоречии (напр. двигательная ОЖ на EV).
     */
    private fun eligible(c: FidCandidate, kind: VehicleKind): Boolean =
        c.requires == null || kind == c.requires || kind == VehicleKind.UNKNOWN

    companion object {
        const val DEFAULT_CONFIRM_ROUNDS = 2
    }
}
