package com.bydmate.app.fork.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicPanelPlacementTest {
    private val w = 520
    private val h = 216
    private val sw = 2560
    private val sh = 1440

    @Test fun aCardOnTheLeftOpensToTheRight() =
        assertEquals(MusicPanelSpot(40 + w, 100, MusicPanelSide.RIGHT), MusicPanelPlacement.spot(40, 100, w, h, sw, sh))

    @Test fun aCardOnTheRightOpensToTheLeft() =
        assertEquals(MusicPanelSpot(2000 - w, 900, MusicPanelSide.LEFT), MusicPanelPlacement.spot(2000, 900, w, h, sw, sh))

    @Test fun noRoomBesideOpensBelow() =
        assertEquals(MusicPanelSide.BELOW, MusicPanelPlacement.spot(0, 100, 900, h, 1000, sh).side)

    @Test fun noRoomBesideNorBelowOpensAbove() =
        assertEquals(MusicPanelSpot(0, 1200 - h, MusicPanelSide.ABOVE), MusicPanelPlacement.spot(0, 1200, 900, h, 1000, sh))

    @Test fun aLeftCardAtTheEdgeOfRoomStillOpensRight() =
        assertEquals(MusicPanelSide.RIGHT, MusicPanelPlacement.spot(sw / 2 - w, 0, w, h, sw, sh).side)
}
