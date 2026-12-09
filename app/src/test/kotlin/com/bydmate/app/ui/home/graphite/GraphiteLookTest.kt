package com.bydmate.app.ui.home.graphite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import com.bydmate.app.ui.skin.graphiteSkinId
import com.bydmate.app.ui.theme.Skins
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphiteLookTest {
    @Test fun schemeIdsRoundTrip() {
        for (s in GrScheme.entries) assertSame(s, GrScheme.fromId(s.id))
        assertEquals(listOf("soft", "dark", "edge", "mocha", "hub", "one", "code", "dilink"), GrScheme.entries.map { it.id })
    }

    @Test fun schemeTitlesAndPalettes() {
        assertEquals(listOf("Soft", "Dark", "Edge", "Mocha", "Hub", "One", "Code", "DiLink"), GrScheme.entries.map { it.title })
        assertSame(GrSoft, GrScheme.SOFT.palette)
        assertSame(GrDark, GrScheme.DARK.palette)
        assertSame(GrEdge, GrScheme.EDGE.palette)
        assertSame(GrMocha, GrScheme.MOCHA.palette)
        assertSame(GrHub, GrScheme.HUB.palette)
        assertSame(GrDiLink, GrScheme.DILINK.palette)
        assertSame(GrOne, GrScheme.ONE.palette)
        assertSame(GrCode, GrScheme.CODE.palette)
    }

    @Test fun everySchemeShowsPastBarsAt70Percent() {
        GrScheme.entries.forEach { assertEquals(it.id, 0.70f, it.palette.dimOpacity, 0f) }
    }

    @Test fun unknownSchemeIsDark() {
        assertSame(GrScheme.DARK, GrScheme.fromId(null))
        assertSame(GrScheme.DARK, GrScheme.fromId("graphite_soft"))
    }

    @Test fun materialIdsRoundTrip() {
        assertEquals(
            listOf(
                "none", "glass", "frosted_glass", "piano_black", "metal", "titanium",
                "sand_fine", "concrete", "honeycomb", "dark_wood",
            ),
            GrMaterial.entries.map { it.id },
        )
        assertEquals(
            listOf(
                "Без материала", "Стекло", "Матовое стекло", "Рояльный лак", "Металл", "Титан",
                "Песок мелкий", "Бетон", "Сота", "Тёмное дерево",
            ),
            GrMaterial.entries.map { it.title },
        )
        for (m in GrMaterial.entries) assertSame(m, GrMaterial.fromId(m.id))
        assertSame(GrMaterial.NONE, GrMaterial.fromId(null))
        assertSame(GrMaterial.NONE, GrMaterial.fromId("marble"))
        assertSame(GrMaterial.SAND_FINE, GrMaterial.fromId("sand_coarse"))
    }

    @Test fun reliefIdsRoundTrip() {
        assertEquals(listOf("flat", "convex", "concave"), GrRelief.entries.map { it.id })
        assertEquals(listOf("Плоский", "Выпуклый", "Вогнутый"), GrRelief.entries.map { it.title })
        for (r in GrRelief.entries) assertSame(r, GrRelief.fromId(r.id))
        assertSame(GrRelief.FLAT, GrRelief.fromId(null))
        assertSame(GrRelief.FLAT, GrRelief.fromId("bumpy"))
    }

    @Test fun defaultLookIsTodays() {
        assertEquals(GrLook(GrMaterial.NONE, GrRelief.FLAT, false), GrLook())
    }

    @Test fun theGraphiteSchemesAreAppSkinsUnderTheirOldIds() {
        // the seven ids the Graphite skins had in 4.4.1.7–4.4.1.8, plus DiLink (owner 2026-12-09)
        assertEquals(
            listOf("graphite_soft", "graphite_dark", "graphite_edge", "graphite_mocha", "graphite_hub", "graphite_one", "graphite_code", "graphite_dilink"),
            GrScheme.entries.map { graphiteSkinId(it) },
        )
        GrScheme.entries.forEach { s -> assertTrue(s.name, Skins.ALL.any { it.id == graphiteSkinId(s) && it.isGraphite }) }
        assertFalse(Skins.byId("graphite").isGraphite) // Graphite Pro stays the app skin it was
    }

    @Test fun thePlainLookKeepsASchemesOwnCards() {
        assertTrue(GrLook().plain)
        assertFalse(GrLook(material = GrMaterial.GLASS).plain)
        assertFalse(GrLook(relief = GrRelief.CONVEX).plain)
        assertFalse(GrLook(edges25d = true).plain)
    }

    @Test fun fontIdsRoundTripAndDefaultIsTheSchemesOwn() {
        for (f in GrFont.entries) assertSame(f, GrFont.fromId(f.id))
        assertSame(GrFont.SKIN, GrFont.fromId(null))
        assertSame(GrFont.SKIN, GrFont.fromId("nope"))
        assertSame(GrFont.INTER, GrFont.fromId("inter")) // a type chosen before stays
    }
}
