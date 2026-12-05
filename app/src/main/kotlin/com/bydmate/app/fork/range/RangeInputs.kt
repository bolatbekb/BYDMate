package com.bydmate.app.fork.range

import com.bydmate.bricks.TankCurve

/**
 * The inputs the honest range forecast needs besides the car's own numbers: the learned consumption (with the
 * «Мой автомобиль» variant already applied), the tank size and the battery capacity/reserve, and the learned
 * litres-by-tank-% [tankCurve]. Built once by the shared source (HomeRangeViewModel) and read by every fork
 * home — retro (Kenwood/Onkyo/C-Drive), «Конструктор» («Две энергии»), Graphite and «Слои». fork-owned.
 */
data class RangeInputs(
    val model: ConsumptionModel = ConsumptionModel(),
    val tankL: Double? = null,
    val capacityKwh: Double? = null,
    val reservePct: Int = RangeLive.DEFAULT_RESERVE_PCT,
    val tankCurve: TankCurve? = null,
)
