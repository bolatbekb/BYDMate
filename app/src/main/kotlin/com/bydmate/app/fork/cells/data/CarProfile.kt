package com.bydmate.app.fork.cells.data

/**
 * Internal placeholder for the pack's cell/probe counts and capacity until the car answers (0x43A) and for the demo —
 * no longer a user choice (the model selector is gone; collection is gated by its own toggle). [cells] and [probes]
 * only stand in until the first reading, [capacityKwh] only while the driver has not entered the capacity.
 */
enum class CarProfile(val id: String, val cells: Int, val probes: Int, val capacityKwh: Double) {
    NONE("none", 0, 0, 0.0),
    LEOPARD5_318("leopard5_318", 184, 24, 31.8),
    ;

    companion object {
        fun byId(id: String?): CarProfile = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class CheckView { WHAT_TO_DO, NORM_BY_CHARGE, RULER, EQUALIZATION }
