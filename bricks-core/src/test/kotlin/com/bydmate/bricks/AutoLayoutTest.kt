package com.bydmate.bricks

import org.junit.Test
import org.junit.Assert.assertEquals

class AutoLayoutTest {
    private val six = listOf("a", "b", "c", "d", "e", "f")

    @Test fun fourByThree() =
        assertEquals(AutoLayoutResult("a", listOf("b", "c", "d", "e"), 2, 1, 1), autoLayout(six, null, 4, 3))

    @Test fun chosenHeroGoesFirst() {
        val r = autoLayout(six, "d", 4, 3)
        assertEquals("d", r.hero)
        assertEquals(listOf("a", "b", "c", "e"), r.small)
    }

    @Test fun heroNotEnabledFallsBackToFirst() = assertEquals("a", autoLayout(six, "zzz", 4, 3).hero)

    @Test fun oneRowHasNoHero() =
        assertEquals(AutoLayoutResult(null, listOf("a", "b"), 2, 0, 4), autoLayout(six, "a", 4, 1))

    @Test fun tallGetsTwoHeroRows() = assertEquals(2, autoLayout(six, null, 6, 4).heroRows)

    @Test fun bigFitsAll() = assertEquals(0, autoLayout(six, null, 12, 6).hidden)

    @Test fun emptyIsEmpty() =
        assertEquals(AutoLayoutResult(null, emptyList(), 2, 0, 0), autoLayout(emptyList(), null, 4, 3))
}
