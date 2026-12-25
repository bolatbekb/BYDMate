package com.bydmate.app.fork.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bydmate.app.data.backup.BackupPart
import com.bydmate.app.fork.air.data.AirDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class ForkHistoryBackupTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val csv = ForkHistoryBackup.Part.Plain("hist.csv", "hist.csv", 1024 * 1024)
    private val db = ForkHistoryBackup.Part.Db("hist.db", "hist.db", 1024 * 1024, schema = 2, table = "samples", open = { null })

    @Before fun setUp() {
        ForkHistoryBackup.providers = listOf(csv, db)
    }

    @After fun tearDown() {
        ForkHistoryBackup.providers = emptyList()
        File(context.filesDir, "hist.csv").delete()
        context.getDatabasePath("hist.db").delete()
    }

    /** A zip holding [entries] (name to bytes). */
    private fun zipOf(vararg entries: Pair<String, ByteArray>): File {
        val f = tmp.newFile()
        ZipOutputStream(FileOutputStream(f)).use { z ->
            for ((name, bytes) in entries) { z.putNextEntry(ZipEntry(name)); z.write(bytes); z.closeEntry() }
        }
        return f
    }

    /** An SQLite file with table [table] at user_version [version]. */
    private fun sqliteBytes(table: String, version: Int, rows: Int = 1): ByteArray {
        val f = tmp.newFile("src.db").also { it.delete() }
        SQLiteDatabase.openOrCreateDatabase(f, null).use { d ->
            d.execSQL("CREATE TABLE $table (id INTEGER PRIMARY KEY, v TEXT)")
            repeat(rows) { d.execSQL("INSERT INTO $table (v) VALUES ('r$it')") }
            d.version = version
        }
        return f.readBytes().also { f.delete() }
    }

    private fun rowsIn(file: File, table: String): Int = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
        .use { d -> d.rawQuery("SELECT COUNT(*) FROM $table", null).use { it.moveToFirst(); it.getInt(0) } }

    @Test fun csvRoundTrip() {
        val live = File(context.filesDir, "hist.csv").apply { writeText("a;b\n1;2\n") }
        val snap = ForkHistoryBackup.snapshot(context, BackupPart.ALL)!!
        val zip = tmp.newFile()
        ZipOutputStream(FileOutputStream(zip)).use { snap.writeTo(it) }
        assertTrue(ZipFile(zip).use { it.getEntry("hist.csv") != null })

        live.writeText("changed")
        ForkHistoryBackup.prepareRestore(context, zip, BackupPart.ALL).commit()
        assertEquals("a;b\n1;2\n", live.readText())
    }

    @Test fun databaseRestoredAndCheckedFirst() {
        val target = context.getDatabasePath("hist.db").apply { parentFile?.mkdirs(); writeBytes(sqliteBytes("samples", 1, rows = 1)) }
        val zip = zipOf("hist.db" to sqliteBytes("samples", 2, rows = 5))
        ForkHistoryBackup.prepareRestore(context, zip, BackupPart.ALL).commit()
        assertEquals(5, rowsIn(target, "samples"))
    }

    @Test fun damagedNewerOrForeignHistoryIsSkippedAndTheLiveOneStays() {
        val target = context.getDatabasePath("hist.db").apply { parentFile?.mkdirs(); writeBytes(sqliteBytes("samples", 1, rows = 1)) }
        listOf(
            "garbage".toByteArray(),
            sqliteBytes("samples", 3),
            sqliteBytes("other", 1),
        ).forEach { bytes ->
            val prepared = ForkHistoryBackup.prepareRestore(context, zipOf("hist.db" to bytes), BackupPart.ALL)
            assertTrue(prepared.swaps.isEmpty())
            prepared.commit()
            assertEquals(1, rowsIn(target, "samples"))
        }
    }

    @Test fun binaryCsvIsRefused() {
        val live = File(context.filesDir, "hist.csv").apply { writeText("mine") }
        ForkHistoryBackup.prepareRestore(context, zipOf("hist.csv" to byteArrayOf(1, 0, 2)), BackupPart.ALL).commit()
        assertEquals("mine", live.readText())
    }

    @Test fun anArchiveWithoutHistoriesLeavesThemAlone() {
        val live = File(context.filesDir, "hist.csv").apply { writeText("mine") }
        val prepared = ForkHistoryBackup.prepareRestore(context, zipOf("bydmate.db" to byteArrayOf(1)), BackupPart.ALL)
        assertTrue(prepared.swaps.isEmpty())
        prepared.commit()
        assertEquals("mine", live.readText())
    }

    @Test fun onlyWithTheTables() {
        File(context.filesDir, "hist.csv").writeText("x")
        assertNull(ForkHistoryBackup.snapshot(context, setOf(BackupPart.SETTINGS)))
        assertTrue(ForkHistoryBackup.prepareRestore(context, zipOf("hist.csv" to "y".toByteArray()), setOf(BackupPart.SETTINGS)).swaps.isEmpty())
    }

    @Test fun demoCarriesNothing() {
        ForkHistoryBackup.providers = emptyList()
        File(context.filesDir, "hist.csv").writeText("x")
        assertNull(ForkHistoryBackup.snapshot(context, BackupPart.ALL))
    }

    @Test fun aHistoryNeverStartedIsNotInTheBackupAndNotCreated() {
        val snap = ForkHistoryBackup.snapshot(context, BackupPart.ALL)!!
        val zip = tmp.newFile()
        ZipOutputStream(FileOutputStream(zip)).use { snap.writeTo(it) }
        ZipFile(zip).use { z -> assertNull(z.getEntry("hist.db")); assertNull(z.getEntry("hist.csv")) }
        assertFalse(context.getDatabasePath("hist.db").exists())
    }

    @Test fun aLiveRoomDatabaseIsCopiedWhole() {
        val room = Room.databaseBuilder(context, AirDatabase::class.java, "air-test.db").allowMainThreadQueries().build()
        try {
            room.openHelper.writableDatabase.execSQL("CREATE TABLE IF NOT EXISTS marker (id INTEGER)")
            ForkHistoryBackup.providers = listOf(
                ForkHistoryBackup.Part.Db("air-test.db", "air-test.db", 64L * 1024 * 1024, AirDatabase.SCHEMA_VERSION, "air_samples") { room },
            )
            val snap = ForkHistoryBackup.snapshot(context, BackupPart.ALL)!!
            val zip = tmp.newFile()
            ZipOutputStream(FileOutputStream(zip)).use { snap.writeTo(it) }
            val prepared = ForkHistoryBackup.prepareRestore(context, zip, BackupPart.ALL)
            assertEquals(1, prepared.swaps.size)
        } finally {
            room.close()
            context.getDatabasePath("air-test.db").delete()
        }
    }
}
