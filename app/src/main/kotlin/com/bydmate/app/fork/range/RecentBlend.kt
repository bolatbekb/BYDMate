package com.bydmate.app.fork.range

/**
 * «Наш алгоритм» честного запаса — вариант C в «Мой автомобиль» (спека 2026-12-08, recent AEC): прогноз
 * подмешивает в наш обученный (по истории) расход недавний расход за 50 км, который машина меряет сама. Её измерение честное и
 * свежее; наша история стабильнее (50 км прыгает). Числитель — полезная энергия от изношенной ёмкости минус
 * резерв — остаётся нашим в [RealRangePredictor]; там же клапан «наш ≤ машинного», поэтому подмешивание может
 * только сделать запас честнее или оставить машинный, но никогда не завысить сверх машины.
 *
 * Машина считает свои 50 км на ВЕСЬ пробег (Leopard 5, 2026-12-08: электро −5,8 кВт·ч/100 в HEV — нетто, двигатель
 * зарядил батарею; бензин 12,4 л/100 на все км). Поэтому бензин переводится на км с двигателем делением на долю
 * двигателя на последних ~50 км наших поездок ([ConsumptionModel.engineShare50]), а электро берётся как расход на км
 * электротяги, только если эти км прошли почти без двигателя.
 *
 * Нет недавнего значения (не разрешено / не годится по доле / вне правдоподобного) — модель остаётся ровно
 * прежней: прогноз такой же, как у A.
 */
object RecentBlend {
    /** Доля недавнего расхода машины, когда известны оба: тянем к свежему, но держим часть истории. Калибровать на логах. */
    const val RECENT_WEIGHT = 0.7
    private const val PER_100 = 100.0

    /** Электро за 50 км — расход электротяги, только если двигатель работал не больше этой доли пути. */
    const val EV_ONLY_SHARE = 0.1

    /** Бензин за 50 км переводится на км с двигателем только от этой доли: меньше — деление раздувает округления. */
    const val MIN_ENGINE_SHARE = 0.5

    /** Модель главной для выбранного [variant]: только C ([RangeVariant.C]) подмешивает недавний расход; A и B — чистая история. */
    fun forHome(model: ConsumptionModel, recent: RecentConsumption, variant: RangeVariant): ConsumptionModel =
        if (variant == RangeVariant.C) apply(model, recent) else model

    /**
     * Mixed driving over the last ~50 km: the engine's share is above the EV-only one and below the fuel one, so the
     * car's figures fit neither (its electric figure is net of what the engine charged) and [apply] keeps A — C = A.
     */
    fun mixed(engineShare50: Double?): Boolean =
        engineShare50 != null && engineShare50 > EV_ONLY_SHARE && engineShare50 < MIN_ENGINE_SHARE

    fun rate(learned: Double?, recent: Double?): Double? = when {
        recent == null -> learned
        learned == null -> recent
        else -> RECENT_WEIGHT * recent + (1 - RECENT_WEIGHT) * learned
    }

    /**
     * [model] (история A, на км) с подмешанным [recent] (на 100 км, как его отдаёт машина). Годный недавний расход
     * поднимает уверенность своего источника до полной: машина его измерила, поэтому наш честный прогноз (с клапаном
     * ≤ машины) берёт верх над её оптимистичным даже на машине без накопленной истории.
     */
    fun apply(model: ConsumptionModel, recent: RecentConsumption): ConsumptionModel {
        val share = model.engineShare50
        val ev = recent.electricKwh100?.div(PER_100)
            ?.takeIf { share != null && share <= EV_ONLY_SHARE && it in RangeEstimator.KWH_PER_KM }
        val fuel = if (share != null && share >= MIN_ENGINE_SHARE) {
            recent.fuelL100?.div(PER_100)?.div(share)?.takeIf { it in RangeEstimator.L_PER_KM }
        } else {
            null
        }
        val full = RealRangePredictor.FULL_CONFIDENCE_KM
        return model.copy(
            kwhPerKm = rate(model.kwhPerKm, ev),
            evKmSeen = if (ev != null) maxOf(model.evKmSeen, full) else model.evKmSeen,
            lPerKm = rate(model.lPerKm, fuel),
            iceKmSeen = if (fuel != null) maxOf(model.iceKmSeen, full) else model.iceKmSeen,
        )
    }
}
