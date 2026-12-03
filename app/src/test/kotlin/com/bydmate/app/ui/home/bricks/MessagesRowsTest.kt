package com.bydmate.app.ui.home.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessagesRowsTest {
    @Test fun widestIsTheLongestMeasured() {
        val texts = listOf("Шины · 1.9", "Тяговая батарея · 12 V", "Масло · низко")
        assertEquals("Тяговая батарея · 12 V", widestText(texts) { it.length })
    }

    @Test fun widestFollowsTheMeasureNotTheLength() {
        val widths = mapOf("iii" to 3, "WW" to 40)
        assertEquals("WW", widestText(widths.keys.toList()) { widths.getValue(it) })
    }

    @Test fun widestOfNothingIsNull() {
        assertNull(widestText(emptyList()) { it.length })
    }

    @Test fun widestIgnoresOrder() {
        val a = listOf("a", "bbbb", "cc")
        assertEquals(widestText(a) { it.length }, widestText(a.reversed()) { it.length })
    }
}
