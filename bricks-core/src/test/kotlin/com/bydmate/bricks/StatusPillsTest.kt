package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusPillsTest {
    @Test fun atMostTwoPillsAreOn() {
        var p = emptyList<StatusPill>()
        p = StatusPills.toggle(p, StatusPill.TEMPS)
        p = StatusPills.toggle(p, StatusPill.RANGE)
        assertEquals(listOf(StatusPill.TEMPS, StatusPill.RANGE), StatusPills.toggle(p, StatusPill.PM25)) // no room
        assertEquals(listOf(StatusPill.RANGE), StatusPills.toggle(p, StatusPill.TEMPS)) // off frees a place
    }

    @Test fun theStoredListKeepsOrderDropsUnknownAndExtra() {
        assertEquals(listOf(StatusPill.ENERGY, StatusPill.TEMPS), StatusPills.decode("energy,bogus,temps,range"))
        assertEquals(emptyList<StatusPill>(), StatusPills.decode(null))
        assertEquals("energy,temps", StatusPills.encode(listOf(StatusPill.ENERGY, StatusPill.TEMPS)))
        assertEquals(listOf(StatusPill.TEMPS), StatusPills.decode("temps,temps"))
    }

    @Test fun energyKeysFollowTheChoiceAndTheTankOnlyOnAPhev() {
        assertEquals("bat.soc" to "phev.fuel", StatusPills.energyKeys(EnergyShow.LEVEL, isPhev = true))
        assertEquals("bat.remain" to "phev.fuelLitres", StatusPills.energyKeys(EnergyShow.REMAIN, isPhev = true))
        assertEquals("bat.toFull" to "phev.fuelToFull", StatusPills.energyKeys(EnergyShow.TO_FULL, isPhev = true))
        assertEquals("bat.soc" to null, StatusPills.energyKeys(EnergyShow.TO_FULL_PCT, isPhev = false))
        assertEquals(EnergyShow.LEVEL, StatusPills.energyShow("nonsense"))
    }

    @Test fun theSubscriptionReadsOnlyThePillsOnScreen() {
        assertEquals(
            setOf("climate.inside", "climate.outside", "range.real"),
            StatusPills.keys(listOf(StatusPill.TEMPS, StatusPill.RANGE), EnergyShow.LEVEL, isPhev = true),
        )
        assertEquals(emptySet<String>(), StatusPills.keys(listOf(StatusPill.PM25), EnergyShow.LEVEL, isPhev = true))
        // every key a pill reads is a catalog metric
        StatusPills.keys(StatusPill.entries, EnergyShow.REMAIN, isPhev = true).forEach { assertEquals(it, Metrics.byKey(it)?.key) }
    }

    @Test fun systemPillReadsNoCarValues() {
        assertEquals(StatusPill.SYSTEM, StatusPills.decode("system").single())
        assertEquals(emptySet<String>(), StatusPills.keys(listOf(StatusPill.SYSTEM), EnergyShow.LEVEL, isPhev = true))
    }
}
