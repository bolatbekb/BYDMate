package com.bydmate.app.fork.fidscan

import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

// fork: the free-space rule, the log file filter, the header and time stamps, and the zip of the logs.
class FidScanFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun `hasRoom is true at the minimum and false one byte below`() {
        assertTrue(hasRoom(MIN_FREE_BYTES))
        assertFalse(hasRoom(MIN_FREE_BYTES - 1))
    }

    @Test fun `isScanLog accepts the two log kinds only`() {
        assertTrue(isScanLog("fidscan-20261121-150000.txt"))
        assertTrue(isScanLog("bydmate_fidrec_20261121_150000.txt"))
        assertFalse(isScanLog("fidscan-logs-20261121-150000.zip"))
        assertFalse(isScanLog("fid-dump-20261119-145140.txt"))
        assertFalse(isScanLog("bydmate_logs_20261119_144725.txt"))
    }

    @Test fun `zipName carries the stamp`() {
        assertEquals("fidscan-logs-20261121-150000.zip", zipName("20261121-150000"))
    }

    @Test fun `wallTimeText carries the date`() {
        // Unit tests run in UTC (app/build.gradle.kts).
        assertEquals("1970-01-02 03:04:05", wallTimeText(((24 + 3) * 3600 + 4 * 60 + 5) * 1000L))
    }

    @Test fun `headerLine of a fresh and of a resumed file`() {
        assertEquals(
            "# bydmate fid scan versionName=4.5.0.1-fidscan started=2026-11-21 15:00:00 fingerprint=BYD/a:12/x",
            headerLine("4.5.0.1-fidscan", "2026-11-21 15:00:00", "BYD/a:12/x", resumed = false, usedBefore = 0L),
        )
        assertEquals(
            "# bydmate fid scan versionName=v started=s fingerprint=f resumed=true used_before=1234",
            headerLine("v", "s", "f", resumed = true, usedBefore = 1234L),
        )
    }

    @Test fun `zipLogs keeps order and content and compresses`() {
        val a = tmp.newFile("a.txt").apply { writeText("V 1 A i=1 d=1.0\n".repeat(13_000)) }
        val b = tmp.newFile("b.txt").apply { writeText("small") }
        val target = File(tmp.root, "out.zip")
        val size = zipLogs(listOf(a, b), target)
        assertEquals(target.length(), size)
        assertTrue(size < a.length() + b.length())
        val names = mutableListOf<String>()
        val texts = mutableListOf<String>()
        ZipInputStream(FileInputStream(target)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                names += e.name
                texts += z.readBytes().toString(Charsets.UTF_8)
            }
        }
        assertEquals(listOf("a.txt", "b.txt"), names)
        assertEquals(listOf(a.readText(), "small"), texts)
    }

    @Test fun `zipLogs with a missing input throws and leaves no target`() {
        val a = tmp.newFile("a.txt").apply { writeText("x") }
        val target = File(tmp.root, "out.zip")
        assertThrows(java.io.IOException::class.java) {
            zipLogs(listOf(a, File(tmp.root, "missing.txt")), target)
        }
        assertFalse(target.exists())
    }

    @Test fun `listCandidate is txt but not a scan log`() {
        assertTrue(isListCandidate("battery.txt"))
        assertTrue(isListCandidate("B.TXT"))
        assertTrue(isListCandidate("fidscan-battery.txt"))
        assertFalse(isListCandidate("fidscan-20261121-232858.txt"))
        assertFalse(isListCandidate("bydmate_fidrec_20261121_120000.txt"))
        assertFalse(isListCandidate("bydmate_fidrec_x.txt"))
        assertFalse(isListCandidate("a.zip"))
    }

    @Test fun `clearableLogs removes every scan log but keeps the chosen list and non-logs`() {
        val poll1 = tmp.newFile("fidscan-20261204-101500.txt").apply { writeText("x") }
        val poll2 = tmp.newFile("fidscan-20261204-110000.txt").apply { writeText("x") }
        val rec = tmp.newFile("bydmate_fidrec_20261204_101500.txt").apply { writeText("x") }
        // The chosen list is named like a scan log (isScanLog is true for it) yet must be kept.
        val chosenList = tmp.newFile("fidscan-battery.txt").apply { writeText("Gb.X=1\n") }
        val otherList = tmp.newFile("mylist.txt").apply { writeText("Gb.X=1\n") }
        val zip = tmp.newFile("fidscan-logs-20261204-120000.zip").apply { writeText("x") }
        val all = listOf(poll1, poll2, rec, chosenList, otherList, zip)

        val toClear = clearableLogs(all, chosenList.absolutePath)
        assertEquals(setOf(poll1, poll2, rec), toClear.toSet())
        assertFalse(chosenList in toClear) // the chosen list stays
        assertFalse(otherList in toClear) // not a scan log
        assertFalse(zip in toClear) // not a .txt log

        // With no list chosen, a scan-log-named file is clearable (nothing to protect).
        assertTrue(chosenList in clearableLogs(all, null))
    }

    @Test fun `readListFile refuses missing and too big files`() {
        val missing = assertThrows(java.io.IOException::class.java) { readListFile(File(tmp.root, "no.txt")) }
        assertEquals("file not found: no.txt", missing.message)
        val big = tmp.newFile("big.txt").apply { writeBytes(ByteArray(MAX_LIST_BYTES + 1)) }
        assertEquals("file too big: big.txt", assertThrows(java.io.IOException::class.java) { readListFile(big) }.message)
        val ok = tmp.newFile("ok.txt").apply { writeText("Gb.X=1\n") }
        assertEquals(ScanListFile(ok.absolutePath, "Gb.X=1\n"), readListFile(ok))
    }
}
