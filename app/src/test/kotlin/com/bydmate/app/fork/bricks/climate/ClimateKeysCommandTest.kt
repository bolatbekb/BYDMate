package com.bydmate.app.fork.bricks.climate

import com.bydmate.app.data.vehicle.CommandTranslator
import com.bydmate.app.data.vehicle.SeatCommand
import com.bydmate.app.data.vehicle.SeatGroup
import com.bydmate.bricks.ClimateKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClimateKeysCommandTest {
    @Test fun `steering levels are the automation level commands`() {
        (1..5).forEach { n ->
            val cmd = climateCommand(ClimateKey.STEERING_HEAT, n)
            assertEquals("方向盘加热${n}档", cmd)
            assertEquals(listOf(CommandTranslator.Resolved("steering_heat_level_$n", n)), CommandTranslator.resolve(cmd))
        }
    }

    @Test fun `steering off is the catalog off command`() {
        val cmd = climateCommand(ClimateKey.STEERING_HEAT, 0)
        assertEquals("关闭方向盘加热", cmd)
        assertEquals(listOf(CommandTranslator.Resolved("steering_heat_off", 1)), CommandTranslator.resolve(cmd))
    }

    @Test fun `seat commands resolve to the driver seat channel`() {
        (0..2).forEach { n ->
            assertEquals(SeatCommand(SeatGroup.DRIVER_HEAT, n), CommandTranslator.resolveSeat(climateCommand(ClimateKey.SEAT_HEAT_DRIVER, n)))
            assertEquals(SeatCommand(SeatGroup.DRIVER_VENT, n), CommandTranslator.resolveSeat(climateCommand(ClimateKey.SEAT_VENT_DRIVER, n)))
        }
        assertEquals("主驾座椅加热关闭", climateCommand(ClimateKey.SEAT_HEAT_DRIVER, 0))
        assertEquals("主驾座椅通风2档", climateCommand(ClimateKey.SEAT_VENT_DRIVER, 2))
    }

    @Test fun `steering state reads as a level only when known`() {
        assertEquals(0, steeringLevelOf(1, null))
        assertEquals(3, steeringLevelOf(2, 3))
        assertNull(steeringLevelOf(2, null))
        assertNull(steeringLevelOf(2, 65535))
        assertNull(steeringLevelOf(0, null))
        assertNull(steeringLevelOf(65535, null))
        assertNull(steeringLevelOf(null, null))
    }

    @Test fun `unreadable config is unknown, not absent`() {
        assertNull(steeringCountOf(null))
        assertNull(steeringCountOf(65535))
        assertEquals(0, steeringCountOf(1))
        assertEquals(3, steeringCountOf(2))
        assertEquals(5, steeringCountOf(6))
    }
}
