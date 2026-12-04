package com.bydmate.app.fork.bricks

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BricksStringsTest {
    private val locales = listOf("values", "values-en", "values-zh", "values-pt", "values-pl", "values-be")

    // Single characters that are legitimate: units, the dash placeholder, zh «强» (the CMA UV level "high").
    private val shortOk = setOf(
        "bricks_unit_pct", "bricks_unit_deg", "bricks_unit_v", "bricks_unit_a", "bricks_unit_l",
        "bricks_label_unknown", "bricks_state_on", "bricks_state_off",
        "bricks_gear_p", "bricks_gear_r", "bricks_gear_n", "bricks_gear_d", "bricks_unit_m",
        "bricks_wx_uv_high",
        "bricks_climate_side_driver", "bricks_climate_side_passenger", // one-letter driver/passenger seat marks
    )

    private fun load(dir: String): Map<String, String> {
        val f = File("src/main/res/$dir/strings_fork_bricks.xml")
        assertTrue("missing $f", f.exists())
        return Regex("""<string name="([^"]+)">([^<]*)</string>""")
            .findAll(f.readText()).associate { it.groupValues[1] to it.groupValues[2] }
    }

    @Test fun sameKeysInEveryLocale() {
        val base = load("values").keys
        locales.forEach { assertEquals(it, base, load(it).keys) }
    }

    @Test fun noOneCharacterStubs() {
        locales.forEach { d ->
            load(d).forEach { (k, v) ->
                if (k !in shortOk) assertTrue("$d/$k = '$v'", v.length > 1)
                assertTrue("$d/$k empty", v.isNotEmpty())
            }
        }
    }
}
