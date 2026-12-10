package com.bydmate.app.fork.navtile

import com.bydmate.bricks.NavMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The helper acts only on the map tile's display, found by this name — never the cluster's. */
class NavTileDaemonNameTest {
    @Test fun theHelperAndTheTileNameTheSameDisplay() = assertEquals(NavMap.VD_NAME, NavTileDaemon.NAME)

    @Test fun neverTheClustersDisplay() = assertNotEquals("BYDMate_Cluster_VD", NavTileDaemon.NAME)
}
