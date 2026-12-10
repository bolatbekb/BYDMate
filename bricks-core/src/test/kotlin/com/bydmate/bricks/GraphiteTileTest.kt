package com.bydmate.bricks

import com.bydmate.bricks.GrBlock.CLIMATE
import com.bydmate.bricks.GrBlock.ENERGY
import com.bydmate.bricks.GrBlock.GALLERY
import com.bydmate.bricks.GrBlock.MEDIA
import com.bydmate.bricks.GrBlock.RANGE
import com.bydmate.bricks.GrBlock.TRIP
import com.bydmate.bricks.GrBlock.WEATHER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The «Graphite» home as a brick (owner 2026-12-09): six blocks, swapped within their group, 3 of 4 low ones. */
class GraphiteTileTest {
    private val spec = BrickTypes.byId(BrickTypes.GRAPHITE)!!

    @Test fun theWholePageForEveryCarWithItsOwnSettings() {
        assertEquals(listOf(BrickSize.C12x6), spec.sizes)
        assertTrue(spec.custom)
        assertFalse(spec.fixedParts) // its blocks are chosen in the panel
        assertFalse(spec.phevOnly)
        assertTrue(Catalog.types(isPhev = false).any { it.id == BrickTypes.GRAPHITE })
    }

    @Test fun theDefaultIsTheGraphiteHome() {
        val t = GraphiteTile.read(emptyMap())
        assertEquals(listOf(RANGE, ENERGY, MEDIA), t.tall)
        assertEquals(listOf(CLIMATE, GALLERY, TRIP), t.low)
    }

    @Test fun theGroups() {
        assertEquals(listOf(RANGE, ENERGY, MEDIA), GrBlock.TALL)
        assertEquals(listOf(CLIMATE, GALLERY, WEATHER, TRIP), GrBlock.LOW)
    }

    @Test fun writtenThenRead() {
        val t = GraphiteTile(listOf(MEDIA, RANGE, ENERGY), listOf(WEATHER, TRIP, CLIMATE))
        val extra = t.write(mapOf("other" to "kept"))
        assertEquals("kept", extra["other"])
        assertEquals(t, GraphiteTile.read(extra))
    }

    @Test fun aBrokenChoiceReadsAsTheDefaultOfThatGroup() {
        val def = GraphiteTile.DEFAULT
        fun read(tall: String, low: String) = GraphiteTile.read(mapOf(GraphiteTile.KEY_TALL to tall, GraphiteTile.KEY_LOW to low))
        assertEquals(def.tall, read("range,range,player", "trip,climate,weather").tall) // a repeat
        assertEquals(listOf(TRIP, CLIMATE, WEATHER), read("range,range,player", "trip,climate,weather").low) // the other group stays
        assertEquals(def.tall, read("range,player", "").tall) // too few
        assertEquals(def.low, read("", "climate,range,trip").low) // a block of the other group
        assertEquals(def.low, read("", "climate,snow,trip").low) // unknown id
    }

    @Test fun choosingABlockShownElsewhereSwapsThem() {
        val t = GraphiteTile.DEFAULT.choose(GrSlot.RIGHT_TOP, RANGE) // range was left
        assertEquals(listOf(MEDIA, ENERGY, RANGE), t.tall)
        val u = GraphiteTile.DEFAULT.choose(GrSlot.CENTRE_TOP, TRIP) // trip was right
        assertEquals(listOf(CLIMATE, TRIP, GALLERY), u.low)
    }

    @Test fun choosingTheHiddenLowBlockReplaces() {
        val t = GraphiteTile.DEFAULT.choose(GrSlot.CENTRE_TOP, WEATHER)
        assertEquals(listOf(CLIMATE, WEATHER, TRIP), t.low)
        assertEquals(GraphiteTile.DEFAULT.tall, t.tall)
    }

    @Test fun aBlockOfTheOtherGroupNeverLands() {
        assertEquals(GraphiteTile.DEFAULT, GraphiteTile.DEFAULT.choose(GrSlot.LEFT_TOP, CLIMATE))
        assertEquals(GraphiteTile.DEFAULT, GraphiteTile.DEFAULT.choose(GrSlot.LEFT_BOTTOM, RANGE))
    }

    @Test fun theSlotsByRow() {
        // top row: tall, low, tall; bottom row: low, tall, low (the Graphite home's grid)
        assertEquals(listOf(GrSlot.LEFT_TOP, GrSlot.CENTRE_TOP, GrSlot.RIGHT_TOP), GrSlot.TOP_ROW)
        assertEquals(listOf(true, false, true), GrSlot.TOP_ROW.map { it.tall })
        assertEquals(listOf(false, true, false), GrSlot.BOTTOM_ROW.map { it.tall })
        val t = GraphiteTile(listOf(MEDIA, RANGE, ENERGY), listOf(WEATHER, TRIP, CLIMATE))
        assertEquals(listOf(MEDIA, TRIP, ENERGY), GrSlot.TOP_ROW.map { t[it] })
        assertEquals(listOf(WEATHER, RANGE, CLIMATE), GrSlot.BOTTOM_ROW.map { t[it] })
    }

    @Test fun theWeatherIsFetchedOnlyWhenTheTileShowsIt() {
        fun layout(extra: Map<String, String>) = BrickLayout(
            pages = listOf(BrickPage("p", listOf(BrickInstance("g", BrickTypes.GRAPHITE, STANDARD_DESIGN, CellRect(0, 0, 12, 6), BrickSettings(extra = extra))))),
        )
        assertFalse(hasWeatherBrick(layout(emptyMap())))
        assertTrue(hasWeatherBrick(layout(GraphiteTile.DEFAULT.choose(GrSlot.CENTRE_TOP, WEATHER).write(emptyMap()))))
    }

    // The retired Graphite home's two switches, carried into its brick (owner 2026-12-10).
    @Test fun theHomeChoiceBecomesTheTiles() {
        assertEquals(GraphiteTile.DEFAULT, GraphiteTile.fromHome(mediaLeft = false, weatherCard = false))
        assertEquals(GraphiteTile(listOf(MEDIA, ENERGY, RANGE), listOf(CLIMATE, GALLERY, TRIP)), GraphiteTile.fromHome(mediaLeft = true, weatherCard = false))
        assertEquals(GraphiteTile(listOf(RANGE, ENERGY, MEDIA), listOf(CLIMATE, WEATHER, TRIP)), GraphiteTile.fromHome(mediaLeft = false, weatherCard = true))
    }
}
