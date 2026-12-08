package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cluster is one finished design: its parts are not the driver's to switch (owner 2026-12-08). */
class FixedPartsTest {
    private val cluster = BrickTypes.byId(BrickTypes.CLUSTER)!!
    private val bat = BrickTypes.byId(BrickTypes.BATTERY)!!

    @Test fun clusterPartsAreFixedOthersAreNot() {
        assertTrue(cluster.fixedParts)
        assertFalse(bat.fixedParts)
    }

    @Test fun toggleAndMoveLeaveAFixedBrickAlone() {
        val s = BrickSettings()
        assertEquals(s, SettingsOps.toggle(s, cluster, "phev.rpm"))
        assertEquals(s, SettingsOps.move(s, cluster, "drive.rpmRear", -1))
    }

    /** A choice stored by an older build (parts switched off) is ignored: the cluster always draws all of them. */
    @Test fun aStoredChoiceIsIgnored() {
        val old = BrickSettings(metrics = listOf("phev.rpm"))
        assertEquals(cluster.metrics, enabledKeys(old, cluster, isPhev = true))
    }

    @Test fun clusterShowsTheEnergyMode() {
        assertTrue("phev.mode" in cluster.metrics)
    }
}
