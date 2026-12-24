package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimateKeysChoiceTest {

    @Test fun nothingStoredIsEveryKey() = assertEquals(ClimateKey.entries, ClimateKeysChoice.read(emptyMap()))

    @Test fun unknownNamesFallBackToEveryKey() =
        assertEquals(ClimateKey.entries, ClimateKeysChoice.read(mapOf(ClimateKeysChoice.KEY to "NOPE")))

    @Test fun readKeepsRowOrder() = assertEquals(
        listOf(ClimateKey.STEERING_HEAT, ClimateKey.SEAT_HEAT_DRIVER),
        ClimateKeysChoice.read(mapOf(ClimateKeysChoice.KEY to "SEAT_HEAT_DRIVER, STEERING_HEAT")),
    )

    @Test fun toggleHidesAndShows() {
        var extra = mapOf("other" to "x")
        for (k in ClimateKey.entries - ClimateKey.SEAT_HEAT_DRIVER) extra = ClimateKeysChoice.toggle(extra, k)
        assertEquals(listOf(ClimateKey.SEAT_HEAT_DRIVER), ClimateKeysChoice.read(extra))
        assertEquals("x", extra["other"])
        extra = ClimateKeysChoice.toggle(extra, ClimateKey.STEERING_HEAT)
        assertEquals(listOf(ClimateKey.STEERING_HEAT, ClimateKey.SEAT_HEAT_DRIVER), ClimateKeysChoice.read(extra))
    }

    @Test fun theLastKeyStays() {
        val one = mapOf(ClimateKeysChoice.KEY to "SEAT_HEAT_DRIVER")
        assertEquals(one, ClimateKeysChoice.toggle(one, ClimateKey.SEAT_HEAT_DRIVER))
    }

    @Test fun smallSizesOnlyWithFewKeys() {
        val all = BrickTypes.CLIMATE_KEYS_SIZES
        val one = BrickSettings(extra = mapOf(ClimateKeysChoice.KEY to "SEAT_HEAT_DRIVER"))
        val two = BrickSettings(extra = mapOf(ClimateKeysChoice.KEY to "SEAT_HEAT_DRIVER,STEERING_HEAT"))
        assertEquals(all, allowedSizes(BrickTypes.CLIMATE_KEYS, one))
        assertEquals(all - BrickSize.C1x1, allowedSizes(BrickTypes.CLIMATE_KEYS, two))
        assertEquals(all - BrickSize.C1x1 - BrickSize.C2x1, allowedSizes(BrickTypes.CLIMATE_KEYS, BrickSettings()))
        assertEquals(allowedSizes(BrickTypes.BATTERY), allowedSizes(BrickTypes.BATTERY, one))
    }

    @Test fun addRefusesOneByOneWithEveryKey() {
        val layout = BrickLayout(pages = listOf(BrickPage("p", emptyList())))
        assertNull(EditOps.add(layout, 0, BrickTypes.CLIMATE_KEYS, BrickSize.C1x1))
        val one = BrickSettings(extra = mapOf(ClimateKeysChoice.KEY to "STEERING_HEAT"))
        assertTrue(EditOps.add(layout, 0, BrickTypes.CLIMATE_KEYS, BrickSize.C1x1, one) != null)
    }

    @Test fun capacityBySize() {
        assertEquals(1, ClimateKeysChoice.capacity(BrickSize.C1x1))
        assertEquals(2, ClimateKeysChoice.capacity(BrickSize.C2x1))
        assertFalse(ClimateKeysChoice.capacity(BrickSize.C3x1) < ClimateKey.entries.size)
    }
}
