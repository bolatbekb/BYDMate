package com.bydmate.docs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ForkReleaseNotesTest {

    @get:Rule val tmp = TemporaryFolder()

    private val notes = """
        # BYDMate 5.2.0.1 (nightly)

        Тестовая сборка на версии автора [5.2.0](https://example.invalid/v5.2.0).

        ## Форк

        ### Плитка «Приложение»
        - Любое приложение.
        - Жесты:
          - одним пальцем — приложению;
          - двумя — страницы.
          На обычных плитках всё как раньше.

        ### Обновление
        - Окно закрывается **само**.

        ## От автора ([5.2.0](https://example.invalid/v5.2.0))
        - Сценарии автора.

        Наши условия работают.

        ## Что проверить в машине
        1. Плитка.
    """.trimIndent()

    @Test
    fun `fork sections become groups, author and checklist are left out`() {
        val md = ForkReleaseNotes.toChangelog("5.2.0.1", nightly = true, markdown = notes)
        assertEquals(
            """
            ## [5.2.0.1] - nightly
            ### Новое
            - Тестовая сборка на версии автора 5.2.0.
            ### Плитка «Приложение»
            - Любое приложение.
            - Жесты:
            - — одним пальцем — приложению;
            - — двумя — страницы. На обычных плитках всё как раньше.
            ### Обновление
            - Окно закрывается **само**.

            """.trimIndent(),
            md,
        )
    }

    @Test
    fun `whats-new heading and numbered points`() {
        val md = ForkReleaseNotes.toChangelog(
            "4.4.1.20", nightly = false,
            markdown = "## Что нового в 4.4.1.20\n\n- Скины.\n\n### После обновления\n1. Перезагрузите.\n",
        )
        assertEquals("## [4.4.1.20]\n### Новое\n- Скины.\n### После обновления\n- Перезагрузите.\n", md)
    }

    @Test
    fun `a file with nothing shown gives nothing`() {
        assertEquals("", ForkReleaseNotes.toChangelog("5.0.0.1", false, "# T\n\n## От автора (5.0.0)\n- x\n"))
    }

    @Test
    fun `prepend puts the newest first, marks nightly, then the author's changelog`() {
        val dir = tmp.newFolder("release-notes")
        dir.resolve("v5.2.0.9.md").writeText("- Девятая.\n")
        dir.resolve("v5.2.0.10.md").writeText("- Десятая.\n")
        dir.resolve("v5.2.0.10.prerelease").writeText("")
        dir.resolve("README.md").writeText("- не версия\n")
        val out = ForkReleaseNotes.prepend("# Changelog\n\n## [5.2.0] - 2026-12-23\n", dir)
        val tenth = out.indexOf("## [5.2.0.10] - nightly")
        val ninth = out.indexOf("## [5.2.0.9]\n")
        val author = out.indexOf("## [5.2.0] - 2026-12-23")
        assertTrue(tenth in 0 until ninth)
        assertTrue(ninth < author)
        assertFalse(out.contains("не версия"))
    }

    @Test
    fun `no dir leaves the changelog as is`() {
        assertEquals("x", ForkReleaseNotes.prepend("x", null))
    }

    @Test
    fun `the generator reads the result`() {
        val md = ForkReleaseNotes.prepend("# Changelog\n", tmp.newFolder("rn").also {
            it.resolve("v5.2.0.1.md").writeText(notes)
            it.resolve("v5.2.0.1.prerelease").writeText("")
        })
        val json = InAppDocsGenerator.generateChangelogJson(md, "ru", "test")
            .replace(Regex("""\\u([0-9a-fA-F]{4})""")) { it.groupValues[1].toInt(16).toChar().toString() }
        assertTrue(json.contains("\"version\":\"5.2.0.1\""))
        assertTrue(json.contains("\"date\":\"nightly\""))
        assertTrue(json.contains("Окно закрывается само."))
        assertFalse(json.contains("Сценарии автора"))
    }
}
