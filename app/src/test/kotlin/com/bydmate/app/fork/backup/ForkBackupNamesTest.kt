package com.bydmate.app.fork.backup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class ForkBackupNamesTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun zip(name: String, entries: Map<String, String>): File =
        File(tmp.root, name).also { f ->
            ZipOutputStream(f.outputStream()).use { z ->
                entries.forEach { (n, c) -> z.putNextEntry(ZipEntry(n)); z.write(c.toByteArray()); z.closeEntry() }
            }
        }

    private val base = mapOf("bydmate.db" to "d", "prefs.json" to "{}", "manifest.json" to """{"appVersionCode":1}""")

    @Test fun `only author entries is original`() {
        assertTrue(ForkBackupNames.isOriginalArchive(zip("bydmate_backup_1.zip", base)))
    }

    @Test fun `ledger entries make it a fork backup`() {
        assertFalse(ForkBackupNames.isOriginalArchive(zip("bydmate_backup_2.zip", base + ("fork_ledger.db" to "x"))))
        assertFalse(ForkBackupNames.isOriginalArchive(zip("bydmate_backup_3.zip", base + ("fork_ledger.json" to "{}"))))
    }

    @Test fun `forkVersion in the manifest makes it a fork backup`() {
        val m = base + ("manifest.json" to """{"appVersionCode":1,"forkVersion":"1.2"}""")
        assertFalse(ForkBackupNames.isOriginalArchive(zip("bydmate_backup_4.zip", m)))
    }

    @Test fun `fork named or unreadable zip gets no label`() {
        assertFalse(ForkBackupNames.isOriginalArchive(zip("bydmate_fork_backup_5.zip", base)))
        assertFalse(ForkBackupNames.isOriginalArchive(File(tmp.root, "bydmate_backup_6.zip").apply { writeText("not a zip") }))
    }
}
