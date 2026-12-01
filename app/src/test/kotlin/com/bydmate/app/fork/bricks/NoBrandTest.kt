package com.bydmate.app.fork.bricks

import java.io.File
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * No file of the constructor names the third-party navigator or a hybrid type (Ruling 14). The navigator's
 * name is built from code points here, so even this test does not spell it.
 */
class NoBrandTest {
    private fun word(vararg cp: Int): String = cp.joinToString("") { String(Character.toChars(it)) }

    private val latin = word(121, 97, 110, 100, 101, 120)
    private val cyrillic = word(1103, 1085, 1076, 1077, 1082, 1089)

    /** IGNORE_CASE in Kotlin also sets UNICODE_CASE, so Cyrillic matches in any case too. */
    private val bad = Regex("$latin|$cyrillic|\\bDM-?[iop]\\b", RegexOption.IGNORE_CASE)

    @Test fun patternCatchesEveryCase() {
        val spellings = listOf(latin, cyrillic).flatMap { w ->
            listOf(w, w.replaceFirstChar { it.uppercaseChar() }, w.uppercase())
        } + listOf("DM-i", "dm-p", "DMo")
        assertTrue(spellings.size == 9)
        spellings.forEach { s -> assertTrue(s.length.toString(), bad.containsMatchIn("route: $s app")) }
    }

    @Test fun noNavigatorBrandNorHybridType() {
        val roots = listOf("../bricks-core/src/main", "src/main/kotlin/com/bydmate/app/fork/bricks", "src/main/kotlin/com/bydmate/app/ui/home/bricks")
        val files = roots.flatMap { File(it).walkTopDown().filter { f -> f.isFile }.toList() } +
            File("src/main/res").walkTopDown().filter { it.isFile && (it.name == "strings_fork_bricks.xml" || it.name.startsWith("bricks_")) }
        assertTrue(files.size > 20)
        files.forEach { f -> assertNull(f.path, bad.find(f.readText())) }
    }
}
