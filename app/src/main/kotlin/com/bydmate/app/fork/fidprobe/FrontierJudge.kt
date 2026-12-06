package com.bydmate.app.fork.fidprobe

import com.bydmate.app.data.autoservice.SentinelDecoder
import com.bydmate.app.data.nativestack.Decoder

/**
 * fork: чистая оценка одного прочитанного слова против кандидата. Та же логика фильтров, что у
 * `FidResolver.judge`: сначала сентинел ([SentinelDecoder]), затем декодирование, затем узкий физический
 * envelope кандидата ([FidCandidate.range]). Правило: при любой неуверенности — Reject, чтобы движок пошёл
 * к следующему кандидату, а не отдал правдоподобный мусор.
 */
object FrontierJudge {

    sealed interface JudgeResult {
        data class Pass(val decoded: Int) : JudgeResult
        data class Reject(val reason: String) : JudgeResult
    }

    /** [word] = сырое слово autoservice (null = чтение не удалось, транспорт молчит). */
    fun judge(candidate: FidCandidate, word: Int?): JudgeResult {
        if (word == null) return JudgeResult.Reject("no answer")
        val decoded = when (candidate.transact) {
            TX_GET_INT -> {
                val cleaned = SentinelDecoder.decodeInt(word) ?: return JudgeResult.Reject("sentinel")
                when (candidate.decoder) {
                    // Температура с CAN-смещением −40 (dev 1014); у «сырых» °C (ОЖ/моторы) decoder = INT_RAW.
                    Decoder.INT_TEMP_C_OFS40 -> cleaned - 40
                    else -> cleaned
                }
            }
            TX_GET_FLOAT -> {
                val f = SentinelDecoder.parseFloatFromShellInt(word) ?: return JudgeResult.Reject("sentinel")
                f.toInt()
            }
            else -> return JudgeResult.Reject("unsupported transact")
        }
        return if (decoded in candidate.range) {
            JudgeResult.Pass(decoded)
        } else {
            JudgeResult.Reject("out of range")
        }
    }

    private const val TX_GET_INT = 5
    private const val TX_GET_FLOAT = 7
}
