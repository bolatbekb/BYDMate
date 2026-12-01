package com.bydmate.app.fork.backup

/**
 * File names of the fork's backups. The original app writes `bydmate_backup_<ts>.zip` into the same
 * public Downloads, so the fork uses its own prefix and only tells the original's files apart.
 */
object ForkBackupNames {
    const val PREFIX = "bydmate_fork_backup_"
    const val AUTO_PREFIX = "bydmate_fork_backup_auto_"
    private const val ORIGINAL_PREFIX = "bydmate_backup_"

    /** A file made by the original app (or by an older fork build): the restore list marks it. */
    fun isOriginal(fileName: String): Boolean = fileName.startsWith(ORIGINAL_PREFIX)
}
