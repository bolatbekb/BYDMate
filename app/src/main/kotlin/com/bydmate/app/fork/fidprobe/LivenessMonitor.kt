package com.bydmate.app.fork.fidprobe

/**
 * fork: детектор «замёрзшего» датчика температуры — ловит правдоподобный, но статичный (неизменный) fid, который
 * статическая проба отличить не может. Наблюдает значения сигнала ПОД НАГРУЗКОЙ (движение/мощность): у исправного
 * датчика за длинный прогон значение меняется (дисперсия > 0, обычно растёт при прогреве). Если за непрерывный
 * прогон под нагрузкой длиной ≥ [windowMs] и ≥ [minLoadedTicks] тиков значение ни разу не изменилось — [Verdict.STUCK]
 * (вызывающий демотит сигнал в прочерк). Любое изменение → [Verdict.ALIVE]. Без нагрузки / нет значения → прогон
 * сбрасывается ([Verdict.WATCHING]); так интервальная нагрузка и прогрев не дают ложного STUCK. Чистая логика.
 *
 * Пороги по умолчанию консервативны и калибруются на реальных логах L5/L8 — чтобы не выкинуть медленный, но живой
 * датчик (он почти всегда сдвигается хоть на 1 °C за несколько минут нагрузки).
 */
class LivenessMonitor(
    private val windowMs: Long = DEFAULT_WINDOW_MS,
    private val minLoadedTicks: Int = DEFAULT_MIN_TICKS,
) {
    enum class Verdict { WATCHING, ALIVE, STUCK }

    private var active = false
    private var runStartMs = 0L
    private var ticks = 0
    private var min = 0
    private var max = 0

    fun offer(value: Int?, underLoad: Boolean, nowMs: Long): Verdict {
        if (value == null || !underLoad) {
            reset()
            return Verdict.WATCHING
        }
        if (!active) {
            active = true
            runStartMs = nowMs
            ticks = 0
            min = value
            max = value
        }
        ticks++
        if (value < min) min = value
        if (value > max) max = value
        if (max != min) {
            reset() // moved → healthy; a new run starts on the next loaded tick
            return Verdict.ALIVE
        }
        val longEnough = (nowMs - runStartMs) >= windowMs && ticks >= minLoadedTicks
        return if (longEnough) {
            reset()
            Verdict.STUCK
        } else {
            Verdict.WATCHING
        }
    }

    private fun reset() {
        active = false
        ticks = 0
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 120_000L // 2 минуты непрерывной нагрузки
        const val DEFAULT_MIN_TICKS = 20
    }
}
