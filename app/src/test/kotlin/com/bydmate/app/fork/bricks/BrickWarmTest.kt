package com.bydmate.app.fork.bricks

import com.bydmate.bricks.ExtraNeed
import com.bydmate.bricks.MetricValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** «Моя панель» opens with what it showed last; one slow source never holds the whole page back. */
class BrickWarmTest {
    @After fun reset() = BrickWarm.clear()

    private fun slow(value: Int, afterMs: Long) = flow { delay(afterMs); emit(value) }

    @Test fun `a part with nothing remembered and a slow source reads null after the grace, then the value`() = runTest {
        val seen = mutableListOf<Pair<Long, Int?>>()
        slow(7, afterMs = 1_000).warmPart(ExtraNeed.LAST_CHARGE).collect { seen += currentTime to it }
        assertEquals(listOf(BrickWarm.GRACE_MS to null, 1_000L to 7), seen)
    }

    @Test fun `a quick source never shows the null`() = runTest {
        assertEquals(listOf(3), flowOf(3).warmPart(ExtraNeed.TARIFF).toList())
    }

    @Test fun `a part starts with its last value in this process, then the fresh one`() = runTest {
        flowOf(5).warmPart(ExtraNeed.COOLANT).toList()
        val seen = mutableListOf<Pair<Long, Int?>>()
        slow(6, afterMs = 1_000).warmPart(ExtraNeed.COOLANT).collect { seen += currentTime to it }
        assertEquals(listOf(0L to 5, 1_000L to 6), seen)
    }

    @Test fun `a remembered null is remembered too`() = runTest {
        flowOf<Int?>(null).warmPart(ExtraNeed.DTC).toList()
        assertEquals(listOf<Int?>(null, 4), slow(4, afterMs = 1_000).warmPart(ExtraNeed.DTC).toList())
    }

    @Test fun `a not-yet value does not replace the remembered one at the start, a real one does`() = runTest {
        flowOf(5).warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == 0 }).toList()
        val seen = mutableListOf<Pair<Long, Int?>>()
        flow { emit(0); delay(500); emit(6) }.warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == 0 })
            .collect { seen += currentTime to it }
        assertEquals(listOf(0L to 5, 500L to 6), seen)
    }

    @Test fun `a not-yet value shows once the hold is over`() = runTest {
        flowOf(5).warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == 0 }).toList()
        val seen = mutableListOf<Pair<Long, Int?>>()
        flow { emit(0); delay(10_000) }.warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == 0 })
            .collect { seen += currentTime to it }
        assertEquals(listOf(0L to 5, BrickWarm.HOLD_MS to 0), seen)
    }

    @Test fun `a not-yet value is never remembered`() = runTest {
        flowOf(5).warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == 0 }).toList()
        flowOf(0).warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == 0 }).toList()
        assertEquals(5, flowOf(7).warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == 0 }).toList().first())
    }

    @Test fun `a finished source still shows its held-back value after the hold`() = runTest {
        flowOf(5).warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == 0 }).toList()
        assertEquals(listOf(5, 0), flowOf(0).warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == 0 }).toList())
    }

    @Test fun `with nothing remembered a not-yet value passes at once`() = runTest {
        assertEquals(listOf(0), flowOf(0).warmPart(ExtraNeed.MOTOR_TEMPS, pending = { it == 0 }).toList())
    }

    @Test fun `a page keeps its last values for the next open`() {
        assertNull(BrickWarm.page(1))
        val values = mapOf<String, MetricValue?>("bat.soc" to null)
        BrickWarm.keepPage(1, values)
        assertEquals(values, BrickWarm.page(1))
        assertNull(BrickWarm.page(0))
    }
}
