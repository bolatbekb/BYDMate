package com.bydmate.app.fork.range

/**
 * «Наш алгоритм» честного запаса — вариант C в «Мой автомобиль» (спека 2026-12-08, recent AEC): прогноз
 * подмешивает в наш обученный (по истории) расход недавний расход за 50 км, который машина меряет сама. Её измерение честное и
 * свежее; наша история стабильнее (50 км прыгает). Числитель — полезная энергия от изношенной ёмкости минус
 * резерв — остаётся нашим в [RealRangePredictor]; там же клапан «наш ≤ машинного», поэтому подмешивание может
 * только сделать запас честнее или оставить машинный, но никогда не завысить сверх машины.
 *
 * Нет недавнего значения (не разрешено / машина ещё не накопила 50 км / вне envelope / ноль) — модель остаётся
 * ровно прежней: прогноз такой же, как без этой функции.
 */
object RecentBlend {
    /** Доля недавнего расхода машины, когда известны оба: тянем к свежему, но держим часть истории. Калибровать на логах. */
    const val RECENT_WEIGHT = 0.7
    private const val PER_100 = 100.0

    /** Модель главной для выбранного [variant]: только C ([RangeVariant.C]) подмешивает недавний расход; A и B — чистая история. */
    fun forHome(model: ConsumptionModel, recent: RecentConsumption, variant: RangeVariant): ConsumptionModel =
        if (variant == RangeVariant.C) apply(model, recent) else model

    fun rate(learned: Double?, recent: Double?): Double? = when {
        recent == null -> learned
        learned == null -> recent
        else -> RECENT_WEIGHT * recent + (1 - RECENT_WEIGHT) * learned
    }

    /**
     * [model] (выбранный вариант A/B, на км) с подмешанным [recent] (на 100 км). Известный недавний расход
     * поднимает уверенность своего источника до полной: машина его измерила, поэтому наш честный прогноз (с
     * клапаном ≤ машины) берёт верх над её оптимистичным даже на машине без накопленной истории.
     */
    fun apply(model: ConsumptionModel, recent: RecentConsumption): ConsumptionModel {
        val ev = recent.electricKwh100?.takeIf { it > 0.0 }?.div(PER_100)
        val fuel = recent.fuelL100?.takeIf { it > 0.0 }?.div(PER_100)
        val full = RealRangePredictor.FULL_CONFIDENCE_KM
        return model.copy(
            kwhPerKm = rate(model.kwhPerKm, ev),
            evKmSeen = if (ev != null) maxOf(model.evKmSeen, full) else model.evKmSeen,
            lPerKm = rate(model.lPerKm, fuel),
            iceKmSeen = if (fuel != null) maxOf(model.iceKmSeen, full) else model.iceKmSeen,
        )
    }
}
