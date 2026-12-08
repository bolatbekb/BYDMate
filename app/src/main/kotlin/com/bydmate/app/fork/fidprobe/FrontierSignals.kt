package com.bydmate.app.fork.fidprobe

import com.bydmate.app.data.nativestack.Decoder
import com.bydmate.app.data.nativestack.VehicleKind

/**
 * fork: «фронтирные» сигналы — те, чьи fid различаются по машинам и которых на части платформ нет вовсе
 * (температура ОЖ, температуры моторов/инверторов). В отличие от ядровых сигналов `FidMap`, здесь нет одной
 * L3-константы с symbol: у каждого сигнала свой УПОРЯДОЧЕННЫЙ список кандидатов, и движок ([FrontierResolver])
 * пробой выбирает первый рабочий, либо честно возвращает [Resolution.Unsupported]. Только чтение, без записи.
 */
enum class FrontierSignal {
    COOLANT_C,
    MOTOR_T_FRONT,
    MOTOR_T_REAR,
    INVERTER_T_FRONT,
    INVERTER_T_REAR,

    /** Недавний средний расход за последние 50 км, который машина считает сама: электро кВт·ч/100 и бензин
     *  л/100. Float-кандидаты (tx=7). Нужны честному прогнозу запаса (реальный недавний расход, не CLTC). */
    ELEC_AEC_50KM,
    FUEL_AEC_50KM,
}

/**
 * Один кандидат-адрес для сигнала.
 * [range] — физический envelope ПОСЛЕ декодирования (для ОЖ/моторов это сырые °C, −39..150; у встроенного
 * декодера `INT_TEMP_C` диапазон уже, он не подходит). [requires] — если задан, кандидат пробуется только когда
 * тип машины не противоречит (двигательная ОЖ не имеет смысла на чистом EV). [pinnedFor] — коды `AutoType`, для
 * которых этот кандидат ставится первым (подтверждённый адрес модели). [source] — человекочитаемое происхождение,
 * только для диагностики.
 */
data class FidCandidate(
    val device: Int,
    val fid: Int,
    val transact: Int = 5, // 5 = getInt, 7 = getFloat
    val decoder: Decoder = Decoder.INT_RAW,
    val range: IntRange,
    val requires: VehicleKind? = null,
    val pinnedFor: Set<Int> = emptySet(),
    val source: String,
)

/** [important] = для сигнала нужно подтверждение несколькими согласованными чтениями (см. [FrontierResolver]). */
data class FrontierSignalSpec(
    val id: FrontierSignal,
    val important: Boolean,
    val candidates: List<FidCandidate>,
)

/** Исход разрешения одного сигнала. */
sealed interface Resolution {
    /** Кандидат прошёл пробу; [confirmed] — прошёл и подтверждение (для important). */
    data class Accepted(val candidate: FidCandidate, val confirmed: Boolean) : Resolution

    /** Ни один кандидат не прошёл — сигнала на этой машине нет. UI показывает прочерк, тревога молчит. */
    data object Unsupported : Resolution

    /** Ещё не пробовали (нет каталога/демона) — читатели ведут себя как при прочерке, но это не окончательно. */
    data object Pending : Resolution
}

/**
 * Реестр кандидатов (данные, не switch). Числа — заводские пины: что подтверждено на известных машинах.
 * Новая машина/находка = добавить строку сюда, без правок логики. Коды AutoType: Leopard 5 = 153.
 */
object FrontierRegistry {
    private const val LEOPARD5 = 153
    private val TEMP_C = -39..150

    // Недавний расход: tx=7 (getFloat), физический envelope для f.toInt() при подборе. Электро машина считает нетто
    // на весь пробег: в HEV двигатель заряжает батарею и значение уходит в минус (L5 2026-12-08: −5,8) — живой fid,
    // не мусор. Годится ли значение для прогноза, решает RecentBlend, не подбор.
    private const val TX_FLOAT = 7
    private val KWH100 = -80..80
    private val L100 = 0..40

    val specs: List<FrontierSignalSpec> = listOf(
        FrontierSignalSpec(
            id = FrontierSignal.COOLANT_C,
            important = true,
            candidates = listOf(
                // Двигательная ОЖ: подтверждена на Leopard 5. На чистом EV не пробуем. На L8 — пока кандидата нет.
                FidCandidate(
                    device = 1006, fid = 843055176, range = TEMP_C,
                    requires = VehicleKind.HYBRID, pinnedFor = setOf(LEOPARD5),
                    source = "L5 Energy.ENGINE_THERMOSTAT_WATER_TEMPERATURE",
                ),
            ),
        ),
        motorSpec(FrontierSignal.MOTOR_T_FRONT, dm40 = 1302331672, what = "front motor"),
        motorSpec(FrontierSignal.MOTOR_T_REAR, dm40 = 1302331756, what = "rear motor"),
        motorSpec(FrontierSignal.INVERTER_T_FRONT, dm40 = 1302331648, what = "front inverter"),
        motorSpec(FrontierSignal.INVERTER_T_REAR, dm40 = 1302331748, what = "rear inverter"),
        // Недавний расход за 50 км (float, tx=7). Коды совпали на L5 и L8 — без привязки к модели: резолвер
        // пробует кандидаты живыми и кэширует рабочий. Envelope — f.toInt() попадает в диапазон (отсекает
        // сентинелы и абсурд). Имена символов по каталогам разные, ориентир — код.
        FrontierSignalSpec(
            id = FrontierSignal.ELEC_AEC_50KM,
            important = false,
            candidates = listOf(
                FidCandidate(device = 1007, fid = 1246777376, transact = TX_FLOAT, range = KWH100, source = "LAST_50KM_POWER_CONSUME (DD)"),
                FidCandidate(device = 1014, fid = 1032863794, transact = TX_FLOAT, range = KWH100, source = "LAST_50KM_POWER_CONSUME (2IN1)"),
            ),
        ),
        FrontierSignalSpec(
            id = FrontierSignal.FUEL_AEC_50KM,
            important = false,
            candidates = listOf(
                FidCandidate(
                    device = 1014, fid = 1246785562, transact = TX_FLOAT, range = L100,
                    requires = VehicleKind.HYBRID, source = "LAST_50KM_AVERAGE_FUEL_CON",
                ),
            ),
        ),
    )

    /** Моторы/инверторы: детектор проверяет только _DM40-кадр (dev 1039), подтверждённый на L5. Если _DM40 нет —
     *  откат на авторские fid из `DiParsData` (они уже переставлены каталогом и живут в основном опросе), поэтому
     *  авторский адрес НЕ кладём кандидатом: его нельзя хардкодить (на другой прошивке у него другой номер). */
    private fun motorSpec(id: FrontierSignal, dm40: Int, what: String) = FrontierSignalSpec(
        id = id,
        important = false,
        candidates = listOf(
            FidCandidate(device = 1039, fid = dm40, range = TEMP_C, pinnedFor = setOf(LEOPARD5), source = "_DM40 $what"),
        ),
    )

    fun spec(id: FrontierSignal): FrontierSignalSpec = specs.first { it.id == id }

    /**
     * A candidate may be probed/kept for [kind]: no requirement, the kind matches, or the kind is still UNKNOWN
     * (don't hide on a car whose type isn't confirmed yet). A definite mismatch (engine coolant on a pure EV) fails.
     */
    fun candidateEligible(c: FidCandidate, kind: VehicleKind): Boolean =
        c.requires == null || kind == c.requires || kind == VehicleKind.UNKNOWN

    /** Сигналы температур моторов/инверторов — читаются из _DM40-кадра, когда он разрешён. */
    val MOTOR_SIGNALS: Set<FrontierSignal> = setOf(
        FrontierSignal.MOTOR_T_FRONT, FrontierSignal.MOTOR_T_REAR,
        FrontierSignal.INVERTER_T_FRONT, FrontierSignal.INVERTER_T_REAR,
    )
}
