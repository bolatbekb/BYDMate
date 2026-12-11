package com.bydmate.app.fork.trips

import com.bydmate.app.fork.range.RangeLive
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * fork: after a process restart the trip log's forecasts need the tank size before the home has opened (4.7.1.9
 * dropped the old warm-up; the trip log then wrote A = B = the car for petrol). One read of the ledger fills it.
 */
class TankWarmTest {
    @After fun reset() { RangeLive.tankL = null }

    @Test fun `an empty tank size is read once from the ledger`() = runTest {
        RangeLive.tankL = null
        var reads = 0
        TankWarm.warm { reads++; 83.0 }
        assertEquals(83.0, RangeLive.tankL!!, 0.0)
        assertEquals(1, reads)
    }

    @Test fun `a known tank size is left alone`() = runTest {
        RangeLive.tankL = 60.0
        var reads = 0
        TankWarm.warm { reads++; 83.0 }
        assertEquals(60.0, RangeLive.tankL!!, 0.0)
        assertEquals(0, reads)
    }

    @Test fun `a failed read leaves it empty`() = runTest {
        RangeLive.tankL = null
        TankWarm.warm { error("no ledger") }
        assertNull(RangeLive.tankL)
    }
}
