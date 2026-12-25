package com.bydmate.app.fork.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.room.RoomDatabase
import com.bydmate.app.data.backup.BackupPart
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * The fork's histories in the author's backup zip, beside the ledger ([com.bydmate.app.fork.ledger.backup.LedgerBackup]):
 * the battery check's cell snapshots (`fork_cells.db`), the outside PM2.5 track (`fork_air.db`) and the range
 * forecasts compared trip by trip (`fork_range_compare.csv`). They travel with [BackupPart.TABLES].
 *
 * Unlike the ledger, a history never stops a backup or a restore: one that is busy at export, or damaged, of a
 * newer schema or missing in the archive, is skipped (logged) and the live one stays. Files go through temp copies,
 * never whole into memory — the cell history may be large. The author's restore skips the unknown entries.
 * [providers] are set by the app only outside demo mode; while they are unset every hook is a no-op. fork-local.
 */
object ForkHistoryBackup {

    private const val TAG = "ForkHistoryBackup"
    private const val TMP_DIR = "fork_history_backup"
    private const val RETRY_SLEEP_MS = 150L
    private const val ATTEMPTS = 3

    /** A history the backup carries: its zip entry and live file, and how a copy of it is checked. */
    sealed class Part(val entry: String, val fileName: String, val maxBytes: Long) {
        /** A Room database: copied after a WAL checkpoint; a restored copy must be intact, of [schema] or older, with [table]. */
        class Db(
            entry: String,
            fileName: String,
            maxBytes: Long,
            val schema: Int,
            val table: String,
            val open: () -> RoomDatabase?,
        ) : Part(entry, fileName, maxBytes)

        /** A plain file in the app's files dir (a CSV): copied as it is; a restored copy must be text. */
        class Plain(entry: String, fileName: String, maxBytes: Long) : Part(entry, fileName, maxBytes)
    }

    /** The histories to carry; empty in demo mode (set at start-up, see [ForkHistoryBackupStartup]). */
    @Volatile var providers: List<Part> = emptyList()

    /** Temp copies of the live histories, ready to go into the zip. */
    class Snapshot internal constructor(private val files: List<Pair<String, File>>) {
        /** Streams every copy into [zip] and deletes it. */
        fun writeTo(zip: ZipOutputStream) {
            for ((entry, file) in files) {
                try {
                    zip.putNextEntry(ZipEntry(entry))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                } finally {
                    file.delete()
                }
            }
        }

        /** Deletes the copies (the zip was not written). */
        fun discard() = files.forEach { it.second.delete() }
    }

    /** Copies of the histories for an export of [parts]; null without [BackupPart.TABLES]. Never throws. */
    @Suppress("TooGenericExceptionCaught") // why: a history that cannot be copied is skipped, the backup goes on
    fun snapshot(context: Context, parts: Set<BackupPart>): Snapshot? {
        if (BackupPart.TABLES !in parts) return null
        val list = providers.ifEmpty { return null }
        val dir = File(context.cacheDir, TMP_DIR).apply { mkdirs() }
        val files = list.mapNotNull { part ->
            try {
                val out = File(dir, part.entry)
                if (copyLive(context, part, out)) part.entry to out else null
            } catch (e: Throwable) {
                Log.w(TAG, "${part.entry}: not in this backup", e)
                null
            }
        }
        return Snapshot(files)
    }

    /** Copies the live [part] to [out]; false when there is nothing to copy or the database stayed busy. */
    private fun copyLive(context: Context, part: Part, out: File): Boolean = when (part) {
        is Part.Plain -> {
            val live = File(context.filesDir, part.fileName)
            live.exists() && live.length() in 1..part.maxBytes && run { live.copyTo(out, overwrite = true); true }
        }
        // a history never started (no file yet) is not opened just for the backup
        is Part.Db -> context.getDatabasePath(part.fileName).exists() && copyDb(part, out)
    }

    /** As the ledger: `wal_checkpoint(TRUNCATE)` with busy=0, then the file is copied inside a write transaction. */
    private fun copyDb(part: Part.Db, out: File): Boolean {
        val db = part.open() ?: return false
        val support = db.openHelper.writableDatabase
        val dbFile = File(support.path ?: return false)
        val wal = File(dbFile.path + "-wal")
        repeat(ATTEMPTS) { attempt ->
            if (attempt > 0) Thread.sleep(RETRY_SLEEP_MS)
            val clean = runCatching {
                support.query("PRAGMA wal_checkpoint(TRUNCATE)").use { c -> c.moveToFirst() && c.getInt(0) == 0 }
            }.getOrDefault(false)
            if (!clean) return@repeat
            support.beginTransaction()
            try {
                if (wal.length() == 0L) {
                    dbFile.copyTo(out, overwrite = true)
                    return true
                }
            } finally {
                support.endTransaction()
            }
        }
        Log.w(TAG, "${part.entry}: busy, not in this backup")
        return false
    }

    /**
     * The histories of [archive] that passed their checks, waiting in temp files; empty without [BackupPart.TABLES]
     * in [selected], in demo mode, or when the archive has none. Never throws.
     */
    @Suppress("TooGenericExceptionCaught") // why: a history that cannot be read is skipped, the restore goes on
    fun prepareRestore(context: Context, archive: File, selected: Set<BackupPart>): Prepared {
        if (BackupPart.TABLES !in selected) return Prepared(emptyList())
        val byEntry = providers.associateBy { it.entry }.ifEmpty { return Prepared(emptyList()) }
        val dir = File(context.cacheDir, TMP_DIR).apply { mkdirs() }
        val found = LinkedHashMap<Part, File>()
        try {
            ZipInputStream(archive.inputStream()).use { zip -> readEntries(zip, byEntry, dir, found) }
        } catch (e: Throwable) {
            Log.w(TAG, "histories not read from the archive", e)
            found.values.forEach { it.delete() }
            return Prepared(emptyList())
        }
        val ok = found.filter { (part, tmp) ->
            val good = runCatching { valid(part, tmp) }.getOrDefault(false)
            if (!good) {
                Log.w(TAG, "${part.entry}: refused, the live one stays")
                tmp.delete()
            }
            good
        }
        return Prepared(ok.map { (part, tmp) -> Swap(part, tmp, targetOf(context, part)) })
    }

    /** Copies each history entry of [zip] (the first of a name) to a temp file in [dir], into [found]. */
    private fun readEntries(zip: ZipInputStream, byEntry: Map<String, Part>, dir: File, found: MutableMap<Part, File>) {
        while (true) {
            val entry = zip.nextEntry ?: break
            val part = byEntry[entry.name]
            if (part != null && part !in found) {
                val tmp = File(dir, "restore-" + part.entry)
                if (copyCapped(zip, tmp, part.maxBytes)) found[part] = tmp else tmp.delete()
            }
            zip.closeEntry()
        }
    }

        private fun targetOf(context: Context, part: Part): File = when (part) {
        is Part.Db -> context.getDatabasePath(part.fileName)
        is Part.Plain -> File(context.filesDir, part.fileName)
    }

    /** Copies the current entry of [zip] to [tmp]; false (nothing kept) past [max] bytes. */
    private fun copyCapped(zip: ZipInputStream, tmp: File, max: Long): Boolean {
        var total = 0L
        tmp.outputStream().use { out ->
            val buf = ByteArray(BUFFER)
            while (true) {
                val n = zip.read(buf)
                if (n < 0) break
                total += n
                if (total > max) return false
                out.write(buf, 0, n)
            }
        }
        return total > 0
    }

    private fun valid(part: Part, file: File): Boolean = when (part) {
        is Part.Plain -> file.readBytes().let { bytes -> bytes.none { it == 0.toByte() } && runCatching { String(bytes, Charsets.UTF_8) }.isSuccess }
        is Part.Db -> SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val intact = db.rawQuery("PRAGMA quick_check", null).use { c -> c.moveToFirst() && c.getString(0).equals("ok", true) }
            val table = db.rawQuery("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(part.table))
                .use { it.moveToFirst() && it.getInt(0) == 1 }
            intact && table && db.version in 1..part.schema
        }
    }

    /** A validated copy that replaces the live history on [commit]. */
    class Swap internal constructor(val part: Part, private val tmp: File, private val target: File) {
        @Suppress("TooGenericExceptionCaught") // why: past the restore's point of no return it must never throw
        internal fun commit() {
            try {
                (part as? Part.Db)?.let { d -> runCatching { d.open.invoke()?.close() } }
                target.parentFile?.mkdirs()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                // a restored database is self-contained: the WAL was folded in at export time
                if (part is Part.Db) listOf("-wal", "-shm", "-journal").forEach { File(target.path + it).delete() }
            } catch (e: Throwable) {
                Log.w(TAG, "${part.entry}: swap failed, the live one stays", e)
                tmp.delete()
            }
        }
    }

    /** The histories a restore will swap in, after the author's swap has returned. */
    class Prepared internal constructor(val swaps: List<Swap>) {
        /** Swaps every validated history in; never throws. */
        fun commit() = swaps.forEach { it.commit() }
    }

    private const val BUFFER = 64 * 1024
}
