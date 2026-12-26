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

class MusicPanelGapTest {
    @Test fun theGapSeparatesThePanelOnEverySide() {
        assertEquals(MusicPanelSpot(40 + 520 + 24, 100, MusicPanelSide.RIGHT), MusicPanelPlacement.spot(40, 100, 520, 216, 2560, 1440, 24))
        assertEquals(MusicPanelSpot(2000 - 24 - 520, 900, MusicPanelSide.LEFT), MusicPanelPlacement.spot(2000, 900, 520, 216, 2560, 1440, 24))
        assertEquals(MusicPanelSpot(0, 100 + 216 + 24, MusicPanelSide.BELOW), MusicPanelPlacement.spot(0, 100, 900, 216, 1000, 1440, 24))
        assertEquals(MusicPanelSpot(0, 1200 - 24 - 216, MusicPanelSide.ABOVE), MusicPanelPlacement.spot(0, 1200, 900, 216, 1000, 1440, 24))
    }

    @Test fun theGapCountsInTheRoom() {
        // 437 + 520 + 520 = 1477 fits a 1500 screen, with the gap of 24 it does not: no room beside, it opens below
        assertEquals(MusicPanelSide.RIGHT, MusicPanelPlacement.spot(437, 0, 520, 216, 1500, 1440).side)
        assertEquals(MusicPanelSide.BELOW, MusicPanelPlacement.spot(437, 0, 520, 216, 1500, 1440, 24).side)
    }
}

class MusicPanelVisibilityTest {
    private val grace = MusicPanelVisibility.PAUSE_GRACE_MS

    @Test fun playingShows() = assertEquals(true, MusicPanelVisibility.shows(true, true, 10_000, 0))

    @Test fun noTrackHides() = assertEquals(false, MusicPanelVisibility.shows(false, true, 10_000, 10_000))

    @Test fun pausedSinceTheStartHides() = assertEquals(false, MusicPanelVisibility.shows(true, false, 10_000, 0))

    @Test fun aFreshPauseStaysForTheGrace() =
        assertEquals(true, MusicPanelVisibility.shows(true, false, 10_000 + grace - 1, 10_000))

    @Test fun aLongPauseHides() = assertEquals(false, MusicPanelVisibility.shows(true, false, 10_000 + grace, 10_000))
}

class MusicPanelLooksTest {
    private val card = CardBox(100, 300, 520, 216)
    private val sw = 2560
    private val sh = 1352

    @Test fun aPickedSideWins() {
        assertEquals(MusicPanelSide.LEFT, MusicPanelPlacement.place(CardBox(700, 300, 520, 216), 520, 216, sw, sh, MusicPanelSidePref.LEFT, 24).side)
        // on auto a card in the right half would open left; picked right, it opens right while there is room
        assertEquals(MusicPanelSide.RIGHT, MusicPanelPlacement.place(CardBox(1400, 300, 520, 216), 520, 216, sw, sh, MusicPanelSidePref.RIGHT, 24).side)
    }

    @Test fun aPickedSideWithNoRoomTakesTheOther() =
        assertEquals(MusicPanelSpot(100 + 520 + 24, 300, MusicPanelSide.RIGHT), MusicPanelPlacement.place(card, 520, 216, sw, sh, MusicPanelSidePref.LEFT, 24))

    @Test fun theStripSitsBelowTheCard() =
        assertEquals(MusicPanelSpot(100, 300 + 216 + 24, MusicPanelSide.BELOW), MusicPanelPlacement.place(card, 520, 96, sw, sh, MusicPanelSidePref.BELOW, 24))

    @Test fun theStripStepsUnderTheButtons() =
        assertEquals(MusicPanelSpot(100, 300 + 216 + 124 + 24, MusicPanelSide.BELOW), MusicPanelPlacement.place(card, 520, 96, sw, sh, MusicPanelSidePref.BELOW, 24, pocket = 124))

    @Test fun theStripGoesAboveWhenTheButtonsLeaveNoRoomBelow() {
        val low = CardBox(100, 1000, 520, 216)
        // 1000 + 216 + 124 + 24 + 96 = 1460 > 1352: no room under the buttons
        assertEquals(MusicPanelSpot(100, 1000 - 24 - 96, MusicPanelSide.ABOVE), MusicPanelPlacement.place(low, 520, 96, sw, sh, MusicPanelSidePref.BELOW, 24, pocket = 124))
    }

    @Test fun theStripAboveAtTheTopEdgeGoesBelow() =
        assertEquals(MusicPanelSide.BELOW, MusicPanelPlacement.place(CardBox(100, 40, 520, 216), 520, 96, sw, sh, MusicPanelSidePref.ABOVE, 24).side)

    @Test fun eachLookKeepsItsOwnSides() {
        assertEquals(MusicPanelSidePref.AUTO, MusicPanelStyle.TWIN.sideOrDefault(MusicPanelSidePref.BELOW))
        assertEquals(MusicPanelSidePref.BELOW, MusicPanelStyle.STRIP.sideOrDefault(MusicPanelSidePref.LEFT))
        assertEquals(MusicPanelSidePref.ABOVE, MusicPanelStyle.STRIP.sideOrDefault(MusicPanelSidePref.ABOVE))
        assertEquals(MusicPanelStyle.TWIN, MusicPanelStyle.fromKey("junk"))
    }
}
