package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.ButtonRef
import org.junit.Assert.assertEquals
import org.junit.Test

class ButtonKeysTest {
    private val tabs = listOf("trips", "charges", "settings")
    private fun tab(r: String) = ButtonRef.Tab(r)
    private fun app(p: String) = ButtonRef.App(p)

    @Test fun repeatsCountOnce() {
        val refs = listOf(tab("trips"), app("a"), tab("trips"), app("a"))
        assertEquals(listOf(tab("trips"), app("a")), buttonKeys(refs, tabs, mapOf("a" to true), 6))
    }

    @Test fun missingTabAndAppAreSkipped() {
        val refs = listOf(tab("gone"), app("x"), tab("charges"), app("a"))
        assertEquals(listOf(tab("charges"), app("a")), buttonKeys(refs, tabs, mapOf("x" to false, "a" to true), 6))
    }

    @Test fun loadingAppHoldsItsSlot() {
        val refs = listOf(app("slow"), tab("trips"))
        assertEquals(listOf(null, tab("trips")), buttonKeys(refs, tabs, emptyMap(), 6))
    }

    @Test fun cutToCapacityAfterSkipping() {
        val refs = listOf(app("x"), tab("trips"), tab("charges"), tab("settings"))
        assertEquals(listOf(tab("trips"), tab("charges")), buttonKeys(refs, tabs, mapOf("x" to false), 2))
    }
}
