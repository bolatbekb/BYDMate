package com.bydmate.app.fork.bricks

import com.bydmate.app.fork.cells.motors.MotorTemps
import com.bydmate.app.fork.range.ConsumptionModel
import com.bydmate.bricks.TankCurve

/**
 * fork (bricks): what a metric reads beyond the dashboard state and the live car data. Every part is null
 * until a page on screen needs it (Ruling 17); [tickMs] is the clock ticker's last beat.
 */
data class BrickExtras(
    val tripRate: Double? = null,
    val range: RangeInputs? = null,
    val cells: CellsReading? = null,
    val dtcCount: Int? = null,
    val alertCount: Int? = null,
    val lastCharge: ChargeLite? = null,
    val todayKm: Double? = null,
    val tickMs: Long = 0L,
    /** Coolant °C (Leopard 5 only), polled while a page shows `phev.coolant`. */
    val coolantC: Int? = null,
    /** Litres per 100 km of the last 7 days' trips with fuel. */
    val fuelWeekL100: Double? = null,
    /** Motor and inverter °C from the one source by the chosen car, while a page shows one of them. */
    val motorTemps: MotorTemps? = null,
)

/**
 * The inputs of the real range forecast besides the car's own numbers (Ruling 18), and the learned
 * [tankCurve] for the litres in the tank (null until there is one).
 */
data class RangeInputs(
    val model: ConsumptionModel,
    val tankL: Double?,
    val capacityKwh: Double?,
    val reservePct: Int,
    val tankCurve: TankCurve? = null,
)

/** The latest stored battery diagnostics measurement (Ruling 3, CELLS). */
data class CellsReading(val spreadMv: Int, val probeMinC: Int?, val probeMaxC: Int?)

/** The last completed charge (Ruling 11). */
data class ChargeLite(val kwh: Double?, val socEnd: Int?, val startMs: Long, val endMs: Long?, val cost: Double?)
