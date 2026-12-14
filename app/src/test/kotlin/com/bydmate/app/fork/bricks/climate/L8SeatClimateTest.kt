package com.bydmate.app.fork.bricks.climate

import com.bydmate.app.data.nativestack.FidCatalog
import com.bydmate.app.data.vehicle.SeatGroup
import com.bydmate.app.fork.seat.FrontSeatVentState
import com.bydmate.bricks.CLIMATE_SEAT_LEVELS
import com.bydmate.bricks.CLIMATE_SEAT_LEVELS_L8
import com.bydmate.bricks.ClimateKey
import com.bydmate.bricks.levelsOf
import com.bydmate.bricks.nextLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Leopard 8 (its owner's findings 2026-12-14): three seat levels, a three-level wheel, the live vent state fids. */
class L8SeatClimateTest {
    @Test fun everyLeopard8CodeGivesThreeSeatLevels() =
        listOf(155, 279, 313, 340, 381, 447).forEach { assertEquals("$it", CLIMATE_SEAT_LEVELS_L8, seatLevelsFor(it)) }

    @Test fun otherCarsAndAnUnknownCodeKeepTwoSeatLevels() {
        assertEquals(CLIMATE_SEAT_LEVELS, seatLevelsFor(153)) // Leopard 5
        assertEquals(CLIMATE_SEAT_LEVELS, seatLevelsFor(260)) // Leopard 3
        assertEquals(CLIMATE_SEAT_LEVELS, seatLevelsFor(null))
    }

    @Test fun aThreeLevelSeatCyclesOffOneTwoThreeOff() {
        val levels = levelsOf(ClimateKey.SEAT_VENT_DRIVER, null, seatLevelsFor(279))
        assertEquals(listOf(1, 2, 3, 0), listOf(0, 1, 2, 3).map { nextLevel(it, levels) })
    }

    @Test fun aLeopard8WheelWithoutLevelsInItsConfigTakesThree() {
        assertEquals(3, steeringLevelsFor(279, 1))
        assertEquals(3, steeringLevelsFor(279, null))
        assertEquals(5, steeringLevelsFor(279, 5)) // the car's own count wins
        assertEquals(0, steeringLevelsFor(279, 0)) // no heated wheel stays none
    }

    @Test fun otherCarsKeepTheirWheelCount() {
        assertEquals(1, steeringLevelsFor(153, 1))
        assertNull(steeringLevelsFor(null, null))
    }

    @Test fun ventStateFidsResolveOnlyTheKnownNumbers() {
        val canFd = FidCatalog(
            mapOf(FrontSeatVentState.DRIVER_SYMBOL to 1335885832, FrontSeatVentState.PASSENGER_SYMBOL to 1335885840),
            emptyMap(),
        )
        assertEquals(1335885832, FrontSeatVentState.stateFid(canFd, SeatGroup.DRIVER_VENT))
        assertEquals(1335885840, FrontSeatVentState.stateFid(canFd, SeatGroup.PASSENGER_VENT))
        assertNull(FrontSeatVentState.stateFid(canFd, SeatGroup.DRIVER_HEAT))
        val other = FidCatalog(mapOf(FrontSeatVentState.DRIVER_SYMBOL to 42), emptyMap())
        assertNull(FrontSeatVentState.stateFid(other, SeatGroup.DRIVER_VENT))
        assertNull(FrontSeatVentState.stateFid(null, SeatGroup.DRIVER_VENT))
    }
}
