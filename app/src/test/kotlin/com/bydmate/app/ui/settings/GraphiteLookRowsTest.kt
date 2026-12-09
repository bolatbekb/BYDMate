package com.bydmate.app.ui.settings

import com.bydmate.app.R
import com.bydmate.app.ui.home.HomeStyle
import com.bydmate.app.ui.theme.Skins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * fork: the Graphite look rows in Settings › Внешний вид. They show with the Graphite home or the
 * «Graphite» skin, which follows them; «Плеер слева» moves the Graphite home's player only.
 */
class GraphiteLookRowsTest {
    @Test fun theLookShowsWithTheGraphiteHomeOrTheGraphiteSkin() {
        Skins.ALL.forEach { assertTrue(it.id, graphiteLookShown(HomeStyle.GRAPHITE, it)) }
        HomeStyle.entries.forEach { assertTrue(it.name, graphiteLookShown(it, Skins.GRAPHITE_HOME)) }
        Skins.ALL.forEach { assertTrue(it.id, graphiteLookShown(HomeStyle.LAYERS, it)) }
        HomeStyle.entries.filter { it != HomeStyle.GRAPHITE && it != HomeStyle.LAYERS }.forEach { home ->
            Skins.ALL.filter { !it.isGraphite }.forEach { assertFalse("$home ${it.id}", graphiteLookShown(home, it)) }
        }
    }

    @Test fun theSchemeHintSaysWhatTheSchemeColours() {
        // with the «Graphite» skin the scheme colours the whole app, otherwise the Graphite home only
        assertEquals(R.string.home_gr_set_scheme_desc_app, schemeHint(Skins.GRAPHITE_HOME))
        Skins.ALL.filter { !it.isGraphite }.forEach { assertEquals(it.id, R.string.home_gr_set_scheme_desc, schemeHint(it)) }
    }

    @Test fun theTwoEnergiesHomeShowsTheSchemeAlone() {
        // «Две энергии» takes only the colours; with the «Graphite» skin the whole look stays, as before
        Skins.ALL.filter { !it.isGraphite }.forEach { assertTrue(it.id, schemeOnly(HomeStyle.LAYERS, it)) }
        assertFalse(schemeOnly(HomeStyle.LAYERS, Skins.GRAPHITE_HOME))
        HomeStyle.entries.filter { it != HomeStyle.LAYERS }.forEach { assertFalse(it.name, schemeOnly(it, Skins.ALL.first { s -> !s.isGraphite })) }
        assertEquals(R.string.fork_layers_scheme_desc, schemeHint(Skins.ALL.first { !it.isGraphite }, HomeStyle.LAYERS))
    }

    @Test fun theMyPanelShowsTheLookForItsGraphiteOrTwoEnergiesBrick() {
        val plain = Skins.ALL.first { !it.isGraphite }
        // a «Graphite» brick takes the whole look, a «Две энергии» brick the scheme alone; none: nothing
        Skins.ALL.forEach { assertTrue(it.id, graphiteLookShown(HomeStyle.BRICKS, it, setOf("graphite"))) }
        Skins.ALL.forEach { assertTrue(it.id, graphiteLookShown(HomeStyle.BRICKS, it, setOf("twoEnergies"))) }
        assertFalse(graphiteLookShown(HomeStyle.BRICKS, plain, setOf("battery", "cluster")))
        assertTrue(schemeOnly(HomeStyle.BRICKS, plain, setOf("twoEnergies")))
        assertFalse(schemeOnly(HomeStyle.BRICKS, plain, setOf("twoEnergies", "graphite")))
        assertFalse(schemeOnly(HomeStyle.BRICKS, Skins.GRAPHITE_HOME, setOf("twoEnergies")))
        assertEquals(R.string.fork_layers_scheme_desc, schemeHint(plain, HomeStyle.BRICKS, setOf("twoEnergies")))
        assertEquals(R.string.home_gr_set_scheme_desc, schemeHint(plain, HomeStyle.BRICKS, setOf("graphite")))
        // another home never reads the panel's bricks
        assertFalse(graphiteLookShown(HomeStyle.STANDARD, plain, setOf("graphite")))
    }

    @Test fun mediaLeftShowsWithTheGraphiteHomeOnly() {
        assertEquals(setOf(HomeStyle.GRAPHITE), HomeStyle.entries.filter { mediaLeftShown(it) }.toSet())
    }
}
