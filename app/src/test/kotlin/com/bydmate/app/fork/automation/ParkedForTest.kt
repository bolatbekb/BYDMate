package com.bydmate.app.fork.automation

import com.bydmate.app.data.remote.diParsData
import com.bydmate.app.ui.automation.TRIGGER_PARAMS
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ParkedForTest {
    @After fun tearDown() = ParkedFor.reset()

    private val t0 = 1_000_000L
    private fun min(n: Long) = t0 + n * 60_000L
    private fun parked() = diParsData(gear = 1, speed = 0)

    @Test fun `counts minutes while parked`() {
        assertEquals(0.0, ParkedFor.value(parked(), t0)!!, 0.0)
        assertEquals(10.0, ParkedFor.value(parked(), min(10))!!, 0.0)
    }

    @Test fun `driving resets it, parking again counts from zero`() {
        ParkedFor.value(parked(), t0)
        assertEquals(0.0, ParkedFor.value(diParsData(gear = 4, speed = 30), min(5))!!, 0.0)
        assertEquals(0.0, ParkedFor.value(parked(), min(5))!!, 0.0)
        assertEquals(3.0, ParkedFor.value(parked(), min(8))!!, 0.0)
    }

    @Test fun `speed above zero is not parked`() {
        assertEquals(0.0, ParkedFor.value(diParsData(gear = 1, speed = 1), t0)!!, 0.0)
    }

    @Test fun `unknown gear or speed gives null`() {
        assertNull(ParkedFor.value(diParsData(gear = null, speed = 0), t0))
        assertNull(ParkedFor.value(diParsData(gear = 1, speed = null), t0))
    }

    @Test fun `the engine reads the parked minutes through ForkConditions`() {
        assertEquals(ParkedFor.PARAM in ForkConditions.PARAMS, true)
        assertNotNull(ForkConditions.value(ParkedFor.PARAM, parked()))
    }

    @Test fun `the catalog offers the parked condition under driving`() {
        val opt = TRIGGER_PARAMS.firstOrNull { it.param == ParkedFor.PARAM }
        assertNotNull(opt)
    }
}
