package com.bydmate.app.ui.home.bricks.custom.cluster

import com.bydmate.bricks.MetricValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The mark on the engine's dial (owner 2026-12-08): «EV» while electric, «PHEV» while the engine may run. */
class ClusterEnergyModeTest {
    @Test fun codesToMarks() {
        assertEquals(EnergyMode.EV, clusterEnergyMode(MetricValue.Code(1)))
        assertEquals(EnergyMode.EV, clusterEnergyMode(MetricValue.Code(2)))
        assertEquals(EnergyMode.PHEV, clusterEnergyMode(MetricValue.Code(3)))
    }

    @Test fun unknownIsNoMark() {
        assertNull(clusterEnergyMode(null))
        assertNull(clusterEnergyMode(MetricValue.Code(0)))
        assertNull(clusterEnergyMode(MetricValue.Num(3.0)))
    }
}
