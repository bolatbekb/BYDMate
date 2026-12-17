package com.bydmate.app.ui.graphite

import androidx.compose.ui.graphics.Color
import com.bydmate.app.ui.theme.Skins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class GraphiteSkinsTest {
    @Test fun palettesMatchSpec() {
        assertEquals(Color(0xFF5AD6A4), GrSoft.electric)
        assertEquals(Color(0xFF03050A), GrDark.bg)
        assertEquals(Color(0x335A96EB), GrEdge.cardEdge)
        assertEquals(Color(0xB8121316), GrSoft.photoShade)
    }

    /** The Graphite schemes are app skins of their own (owner 2026-12-09), after the others, under their old ids. */
    @Test fun theGraphiteSchemesAreAppSkins() {
        assertEquals(
            listOf(
                "classic", "cockpit", "graphite", "volt", "telemetry", "oled",
                "arctic", "desert", "rally", "aurora", "sakura", "moss", "lagoon", "plum", "ember",
                "graphite_soft", "graphite_dark", "graphite_edge",
                "graphite_mocha", "graphite_hub", "graphite_one", "graphite_code", "graphite_dilink",
            ),
            Skins.ALL.map { it.id },
        )
        assertEquals("Graphite Pro", Skins.byId("graphite").title)
        assertEquals("DiLink", Skins.byId("graphite_dilink").title)
        assertEquals("Mocha", Skins.byId("graphite_mocha").title)
    }

    @Test fun anUnknownSkinFallsBackToClassic() {
        for (id in listOf("graphite_home", "graphite_neon", "nope", null)) assertSame(Skins.CLASSIC, Skins.byId(id))
    }
}
