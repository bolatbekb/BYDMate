package com.bydmate.app.fork.bricks.photos

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.bydmate.bricks.PhotoDoc
import com.bydmate.bricks.pickPhotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a photo folder holds (Ruling 15): its photos, none, or no access (no grant, gone, a failure). */
sealed interface FolderListing {
    data class Ok(val docs: List<PhotoDoc>) : FolderListing
    data object Empty : FolderListing
    data object NoAccess : FolderListing
}

/**
 * The photo slider's folder: a tree picked with OpenDocumentTree, read through its persisted grant.
 * The listing is one level deep (no subfolders), the photos by [pickPhotos] (mime, name order, at most 200).
 */
object PhotoFolder {
    private const val TAG = "BricksPhotos"

    private val COLUMNS = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        DocumentsContract.Document.COLUMN_SIZE,
    )

    /** The photos of [treeUri], on IO; any failure (no grant on this device, the folder gone) is [FolderListing.NoAccess]. */
    @Suppress("TooGenericExceptionCaught") // a provider may throw anything; every failure is «no access»
    suspend fun list(context: Context, treeUri: String): FolderListing = withContext(Dispatchers.IO) {
        try {
            val tree = Uri.parse(treeUri)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            val docs = ArrayList<PhotoDoc>()
            val cursor = context.contentResolver.query(children, COLUMNS, null, null, null)
                ?: return@withContext FolderListing.NoAccess
            cursor.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    docs += PhotoDoc(
                        id = id,
                        name = c.getString(1).orEmpty(),
                        mime = c.getString(2),
                        modifiedMs = if (c.isNull(3)) 0L else c.getLong(3),
                        sizeBytes = if (c.isNull(4)) 0L else c.getLong(4),
                    )
                }
            }
            val photos = pickPhotos(docs)
            if (photos.isEmpty()) FolderListing.Empty else FolderListing.Ok(photos)
        } catch (e: Exception) {
            Log.w(TAG, "folder listing failed: ${e.javaClass.simpleName}")
            FolderListing.NoAccess
        }
    }

    /** The folder's own name as its provider shows it, on IO; null when it cannot be read. */
    @Suppress("TooGenericExceptionCaught")
    suspend fun name(context: Context, treeUri: String): String? = withContext(Dispatchers.IO) {
        try {
            val tree = Uri.parse(treeUri)
            val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            context.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        } catch (e: Exception) {
            Log.w(TAG, "folder name failed: ${e.javaClass.simpleName}")
            null
        }
    }

    /** Keeps the read grant of a picked [uri] across restarts; false when the provider refuses it. */
    fun take(context: Context, uri: Uri): Boolean = try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        true
    } catch (e: SecurityException) {
        Log.w(TAG, "grant refused: ${e.javaClass.simpleName}")
        false
    }

    /** Gives back the read grant of [uri] (a folder no brick uses any more); a grant already gone is fine. */
    fun release(context: Context, uri: String) {
        try {
            context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            Log.w(TAG, "grant release: ${e.javaClass.simpleName}")
        }
    }

    /**
     * Gives back every folder grant of the app that [keep] does not hold. The slider is the only user of
     * persisted grants in the app; this closes the grants an edit session left behind («Отмена», «Готово»).
     */
    fun releaseUnused(context: Context, keep: Set<String>) {
        for (perm in context.contentResolver.persistedUriPermissions) {
            val uri = perm.uri.toString()
            if (perm.isReadPermission && uri !in keep) release(context, uri)
        }
    }
}

/**
 * Set while the folder picker is open: the picker stops the home, and the edit session must not end
 * then (its settings panel would go and the picked folder would be lost).
 */
object PhotoPick {
    @Volatile var open: Boolean = false
}
