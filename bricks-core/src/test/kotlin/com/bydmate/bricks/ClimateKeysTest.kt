package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClimateKeysTest {
    private fun cycle(start: Int, levels: Int, steps: Int): List<Int?> {
        val out = mutableListOf<Int?>(start)
        repeat(steps) { out += nextLevel(out.last(), levels) }
        return out
    }

    @Test fun `steering 3 levels cycles off 1 2 3 off`() {
        val levels = levelsOf(ClimateKey.STEERING_HEAT, 3)
        assertEquals(3, levels)
        assertEquals(listOf(0, 1, 2, 3, 0), cycle(0, levels!!, 4))
    }

    @Test fun `steering 5 levels cycles to 5 then off`() {
        val levels = levelsOf(ClimateKey.STEERING_HEAT, 5)
        assertEquals(5, levels)
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 0), cycle(0, levels!!, 6))
    }

    @Test fun `steering not equipped sends nothing`() {
        val levels = levelsOf(ClimateKey.STEERING_HEAT, 0)
        assertEquals(0, levels)
        assertNull(nextLevel(0, levels))
        assertNull(nextLevel(1, levels))
    }

    @Test fun `unknown state sends nothing`() {
        assertNull(levelsOf(ClimateKey.STEERING_HEAT, null))
        assertNull(nextLevel(0, levelsOf(ClimateKey.STEERING_HEAT, null)))
        assertNull(nextLevel(null, 3))
        assertNull(nextLevel(null, levelsOf(ClimateKey.SEAT_HEAT_DRIVER, null)))
        assertNull(nextLevel(-1, 2))
    }

    @Test fun `seat cycles off 1 2 off`() {
        listOf(
            ClimateKey.SEAT_HEAT_DRIVER, ClimateKey.SEAT_VENT_DRIVER,
            ClimateKey.SEAT_HEAT_PASSENGER, ClimateKey.SEAT_VENT_PASSENGER,
        ).forEach { key ->
            val levels = levelsOf(key, null)
            assertEquals(key.name, 2, levels)
            assertEquals(key.name, listOf(0, 1, 2, 0), cycle(0, levels!!, 3))
        }
    }

    @Test fun `only the two passenger seats are flagged passenger`() {
        assertEquals(
            listOf(ClimateKey.SEAT_HEAT_PASSENGER, ClimateKey.SEAT_VENT_PASSENGER),
            ClimateKey.entries.filter { it.isPassenger },
        )
    }

    @Test fun `seat at 3 from the car turns off next`() {
        assertEquals(0, nextLevel(3, levelsOf(ClimateKey.SEAT_HEAT_DRIVER, 5)))
        assertEquals(0, nextLevel(5, levelsOf(ClimateKey.SEAT_VENT_DRIVER, null)))
    }

    @Test fun `steering one level toggles on and off`() {
        val levels = levelsOf(ClimateKey.STEERING_HEAT, 1)
        assertEquals(1, levels)
        assertEquals(listOf(0, 1, 0, 1), cycle(0, levels!!, 3))
        assertEquals(0, nextLevel(2, levels))
    }
}
