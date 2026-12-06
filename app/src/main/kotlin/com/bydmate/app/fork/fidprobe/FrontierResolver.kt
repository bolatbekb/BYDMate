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
        only: Set<FrontierSignal>? = null,
    ): Outcome {
        var anyRead = false
        var anyWord = false

        suspend fun readWord(c: FidCandidate): Int? {
            anyRead = true
            val word = probe.read(listOf(FidProbeRequest(c.device, c.fid, c.transact))).firstOrNull()
            if (word != null) anyWord = true
            return word
        }

        val active = if (only == null) specs else specs.filter { it.id in only }
        val resolved = LinkedHashMap<FrontierSignal, Resolution>()
        for (spec in active) {
            resolved[spec.id] = resolveOne(spec, kind, autoType, confirmRounds, ::readWord)
        }
        return Outcome(resolved, transportDead = anyRead && !anyWord)
    }

    /**
     * Outcome for one signal. A candidate that answered a word (even a sentinel) but was rejected makes the signal
     * [Resolution.Unsupported] (genuinely the wrong/absent fid here); so does a known kind with no eligible candidate
     * at all (e.g. engine coolant on a pure EV). A signal whose eligible candidates ALL returned null — never
     * answered (transport momentarily quiet, frame not broadcast yet) — stays [Resolution.Pending] so a later pass
     * can still find it; it is never cached. The first candidate that passes ([confirmRounds] consistent passes for
     * an important signal) wins.
     */
    private suspend fun resolveOne(
        spec: FrontierSignalSpec,
        kind: VehicleKind,
        autoType: Int?,
        confirmRounds: Int,
        readWord: suspend (FidCandidate) -> Int?,
    ): Resolution {
        val ordered = orderCandidates(spec.candidates, autoType).filter { FrontierRegistry.candidateEligible(it, kind) }
        // No candidate applies to this (known, non-UNKNOWN) kind — e.g. engine coolant on a pure EV. That is a
        // definite "absent here", not a transient "didn't answer yet": Unsupported, and never pointlessly retried.
        if (ordered.isEmpty()) return Resolution.Unsupported
        var answered = false
        for (c in ordered) {
            val rounds = if (spec.important) maxOf(1, confirmRounds) else 1
            var pass = true
            repeat(rounds) {
                if (pass) {
                    val word = readWord(c)
                    if (word != null) answered = true
                    if (FrontierJudge.judge(c, word) !is FrontierJudge.JudgeResult.Pass) pass = false
                }
            }
            if (pass) return Resolution.Accepted(c, confirmed = spec.important)
        }
        return if (answered) Resolution.Unsupported else Resolution.Pending
    }

    /** Закреплённые за данным AutoType кандидаты идут первыми (порядок внутри групп сохраняется). */
    private fun orderCandidates(candidates: List<FidCandidate>, autoType: Int?): List<FidCandidate> {
        if (autoType == null) return candidates
        val (pinned, rest) = candidates.partition { autoType in it.pinnedFor }
        return pinned + rest
    }

    companion object {
        const val DEFAULT_CONFIRM_ROUNDS = 2
    }
}
