package com.bydmate.app.fork.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.bydmate.app.R
import com.bydmate.app.fork.ledger.backup.LedgerBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipFile

/**
 * File names of the fork's backups. The original app writes `bydmate_backup_<ts>.zip` into the same
 * public Downloads, so the fork uses its own prefix and only tells the original's files apart.
 */
object ForkBackupNames {
    const val PREFIX = "bydmate_fork_backup_"
    const val AUTO_PREFIX = "bydmate_fork_backup_auto_"
    private const val ORIGINAL_PREFIX = "bydmate_backup_"

    /** A file made by the original app (or by an older fork build): the restore list marks it. */
    private fun isOriginal(fileName: String): Boolean = fileName.startsWith(ORIGINAL_PREFIX)

    private const val MANIFEST = "manifest.json"
    private const val MAX_MANIFEST_BYTES = 4096

    /**
     * True only for an archive the original app made: the name has its prefix and the zip carries no
     * fork content (ledger entries, `forkVersion` in the manifest). Unreadable zip: false (no label).
     */
    fun isOriginalArchive(file: File): Boolean {
        if (!isOriginal(file.name)) return false
        return try {
            ZipFile(file).use { zip ->
                val names = zip.entries().asSequence().map { it.name }.toSet()
                if (LedgerBackup.ENTRY_DB in names || LedgerBackup.ENTRY_META in names) return false
                val entry = zip.getEntry(MANIFEST) ?: return false
                if (entry.size > MAX_MANIFEST_BYTES) return false
                val manifest = zip.getInputStream(entry).use { it.readBytes() }.decodeToString()
                !JSONObject(manifest).has("forkVersion")
            }
        } catch (_: Exception) {
            false
        }
    }
}

/** Date line of a restore-list row; the original app's archives get a label once the zip is checked off the main thread. */
@Composable
fun forkBackupDateLine(file: File, date: String): String {
    var original by remember(file) { mutableStateOf(false) }
    LaunchedEffect(file) { original = withContext(Dispatchers.IO) { ForkBackupNames.isOriginalArchive(file) } }
    return if (original) date + " · " + stringResource(R.string.fork_backup_original_label) else date
}
