package com.bydmate.app.fork.library

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * fork: tools/scenario-lint.py (the check of scenario pull requests) reads what BYDMate knows from these sources. Running
 * it here keeps it in step with the app: renaming a set it reads, or adding an index field without teaching the lint,
 * fails the full test run. Skipped where there is no python3.
 */
class ScenarioLintScriptTest {
    @Test fun `the scenario lint passes on the repository`() {
        val root = File("..").canonicalFile
        val script = File(root, "tools/scenario-lint.py")
        assumeTrue("no python3", runCatching { ProcessBuilder("python3", "--version").start().waitFor() == 0 }.getOrDefault(false))
        val p = ProcessBuilder("python3", script.path).directory(root).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor(60, TimeUnit.SECONDS)
        assertEquals(out, 0, p.exitValue())
    }
}
