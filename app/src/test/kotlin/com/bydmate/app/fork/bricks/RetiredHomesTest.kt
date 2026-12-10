package com.bydmate.app.fork.bricks

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.GraphiteTile
import com.bydmate.bricks.Pages
import com.bydmate.bricks.Templates
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Graphite and «Две энергии» homes retired for their bricks (owner 2026-12-10). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class RetiredHomesTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val home get() = ctx.getSharedPreferences("bydmate_home", Context.MODE_PRIVATE)
    private val bricks get() = ctx.getSharedPreferences(BrickLayoutStore.PREFS_NAME, Context.MODE_PRIVATE)
    private val store get() = BrickLayoutStore(bricks)

    @Before @After fun clean() {
        home.edit().clear().commit()
        bricks.edit().clear().commit()
    }

    @Test fun eachRetiredHomeHasItsBrick() {
        assertEquals(BrickTypes.GRAPHITE, RetiredHomes.tileFor("graphite"))
        assertEquals(BrickTypes.GRAPHITE, RetiredHomes.tileFor("hybrid"))
        assertEquals(BrickTypes.GRAPHITE, RetiredHomes.tileFor("cdrive"))
        assertEquals(BrickTypes.TWO_ENERGIES, RetiredHomes.tileFor("layers"))
        for (id in listOf(null, "bricks", "standard", "kenwood", "radio")) assertNull(RetiredHomes.tileFor(id))
    }

    @Test fun theGraphiteHomeComesBackWithItsSwitches() {
        home.edit().putBoolean("graphite_media_left", true).putBoolean("weather_card", true).commit()
        RetiredHomes.migrate(ctx, "graphite")
        val extra = GraphiteTile.fromHome(mediaLeft = true, weatherCard = true).write(emptyMap())
        assertEquals(Pages.withFrontTile(Templates.default(false), BrickTypes.GRAPHITE, extra), store.load(false))
        assertFalse(home.contains("graphite_media_left"))
        assertFalse(home.contains("weather_card"))
    }

    @Test fun theTwoEnergiesHomeComesBackAsItsBrick() {
        RetiredHomes.migrate(ctx, "layers")
        assertEquals(Pages.withFrontTile(Templates.default(true), BrickTypes.TWO_ENERGIES), store.load(true))
    }

    @Test fun anyOtherHomeLeavesTheLayout() {
        RetiredHomes.migrate(ctx, "kenwood")
        RetiredHomes.migrate(ctx, null)
        assertEquals(Templates.default(false), store.load(false))
        assertFalse(bricks.contains(BrickLayoutStore.KEY_FRONT_TILE))
    }
}
