package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimateKeysChoiceTest {

    @Test fun nothingStoredIsEveryKey() = assertEquals(ClimateKeysChoice.OFFERED, ClimateKeysChoice.read(emptyMap()))

    @Test fun unknownNamesFallBackToEveryKey() =
        assertEquals(ClimateKeysChoice.OFFERED, ClimateKeysChoice.read(mapOf(ClimateKeysChoice.KEY to "NOPE")))

    @Test fun readKeepsRowOrder() = assertEquals(
        listOf(ClimateKey.STEERING_HEAT, ClimateKey.SEAT_HEAT_DRIVER),
        ClimateKeysChoice.read(mapOf(ClimateKeysChoice.KEY to "SEAT_HEAT_DRIVER, STEERING_HEAT")),
    )

    @Test fun toggleHidesAndShows() {
        var extra = mapOf("other" to "x")
        for (k in ClimateKeysChoice.OFFERED - ClimateKey.SEAT_HEAT_DRIVER) extra = ClimateKeysChoice.toggle(extra, k)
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

    @Test fun rearKeysHidden() {
        assertFalse(ClimateKeysChoice.OFFERED.any { it.isRear })
        val saved = mapOf(ClimateKeysChoice.KEY to "SEAT_HEAT_REAR_LEFT,SEAT_HEAT_DRIVER")
        assertEquals(listOf(ClimateKey.SEAT_HEAT_DRIVER), ClimateKeysChoice.read(saved))
        assertEquals(saved, ClimateKeysChoice.toggle(saved, ClimateKey.SEAT_HEAT_REAR_RIGHT))
    }

    @Test fun smallTileSwapsKeys() {
        val one = mapOf(ClimateKeysChoice.KEY to "SEAT_HEAT_DRIVER")
        val swapped = ClimateKeysChoice.toggle(one, ClimateKey.STEERING_HEAT, capacity = 1)
        assertEquals(listOf(ClimateKey.STEERING_HEAT), ClimateKeysChoice.read(swapped))
        val two = mapOf(ClimateKeysChoice.KEY to "SEAT_HEAT_DRIVER,SEAT_HEAT_PASSENGER")
        val next = ClimateKeysChoice.toggle(two, ClimateKey.STEERING_HEAT, capacity = 2)
        assertEquals(listOf(ClimateKey.STEERING_HEAT, ClimateKey.SEAT_HEAT_PASSENGER), ClimateKeysChoice.read(next))
    }

    @Test fun catalogAddsSmallTileWithItsKeys() {
        val layout = BrickLayout(pages = listOf(BrickPage("p", emptyList())))
        val one = startSettings(BrickTypes.CLIMATE_KEYS, BrickSize.C1x1)
        assertEquals(listOf(ClimateKey.SEAT_HEAT_DRIVER), ClimateKeysChoice.read(one.extra))
        assertTrue(EditOps.add(layout, 0, BrickTypes.CLIMATE_KEYS, BrickSize.C1x1, one) != null)
        val two = startSettings(BrickTypes.CLIMATE_KEYS, BrickSize.C2x1)
        assertTrue(EditOps.add(layout, 0, BrickTypes.CLIMATE_KEYS, BrickSize.C2x1, two) != null)
        assertEquals(BrickSettings(), startSettings(BrickTypes.CLIMATE_KEYS, BrickSize.S))
        assertEquals(BrickSettings(), startSettings(BrickTypes.BATTERY, BrickSize.C1x1))
    }
}
