package com.bydmate.app.fork.range

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class RangeTableTextTest {
    @Test fun signedDifferences() {
        assertEquals("+182", RangeTableText.signed(182))
        assertEquals("−42", RangeTableText.signed(-42))
        assertEquals("0", RangeTableText.signed(0))
        assertEquals("—", RangeTableText.signed(null))
    }

    @Test fun per100UsesLocaleDecimals() {
        assertEquals("38,5", RangeTableText.per100(0.385, Locale.forLanguageTag("ru")))
        assertEquals("10.3", RangeTableText.per100(0.103, Locale.ENGLISH))
        assertNull(RangeTableText.per100(null, Locale.ENGLISH))
    }

    @Test fun historyKm() {
        assertEquals("412", RangeTableText.km(411.6))
        assertEquals("0", RangeTableText.km(Double.NaN))
    }

    /** The car's own 50-km figures as it shows them, minus included (the engine charged the pack). */
    @Test fun carsOwnPer100KeepsTheSign() {
        val ru = Locale.forLanguageTag("ru")
        assertEquals("−5,8", RangeTableText.carPer100(-5.8, ru))
        assertEquals("12,4", RangeTableText.carPer100(12.4, ru))
        assertNull(RangeTableText.carPer100(null, ru))
        assertNull(RangeTableText.carPer100(Double.NaN, ru))
    }
}
