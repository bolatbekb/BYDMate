package com.bydmate.app.fork.seat

import com.bydmate.app.data.nativestack.FidCatalog
import com.bydmate.app.data.vehicle.SeatGroup

/**
 * fork: dev=1023 read-side state fids of the front seat VENTILATION on the fallback channel — the twins of the
 * author's `FrontSeatHeatState` (on those cars the dev=1000 vent fields stay 0 with the seat running). Same
 * encoding: 1 = off, 2..6 = on (level = value − 1). The CanFD fids come from a live Song L dump and were
 * confirmed on a Leopard 8 by its owner; the non-CanFD ones are CanFD + 16, as with the heat pairs. Any other
 * fid or a missing catalog resolves to null and the caller keeps the dev=1000 snapshot.
 */
internal object FrontSeatVentState {
    const val DRIVER_SYMBOL = "Setting.SET_DRIVER_SEAT_VENTILATING_STATE"
    const val PASSENGER_SYMBOL = "Setting.SET_PASSENGER_SEAT_VENTILATING_STATE"
    val SYMBOLS: List<String> = listOf(DRIVER_SYMBOL, PASSENGER_SYMBOL)

    private val KNOWN_DRIVER_FIDS = setOf(1335885832, 1335885848)
    private val KNOWN_PASSENGER_FIDS = setOf(1335885840, 1335885856)

    fun stateFid(catalog: FidCatalog?, group: SeatGroup): Int? {
        catalog ?: return null
        return when (group) {
            SeatGroup.DRIVER_VENT -> catalog.fidOf(DRIVER_SYMBOL)?.takeIf { it in KNOWN_DRIVER_FIDS }
            SeatGroup.PASSENGER_VENT -> catalog.fidOf(PASSENGER_SYMBOL)?.takeIf { it in KNOWN_PASSENGER_FIDS }
            SeatGroup.DRIVER_HEAT, SeatGroup.PASSENGER_HEAT -> null
        }
    }
}
