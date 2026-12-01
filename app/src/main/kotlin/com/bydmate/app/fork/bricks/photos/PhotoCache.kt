package com.bydmate.app.fork.bricks.photos

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.bydmate.bricks.CropRect
import com.bydmate.bricks.PHOTO_JPEG_QUALITY
import com.bydmate.bricks.PhotoDoc
import com.bydmate.bricks.PxSize
import com.bydmate.bricks.centerCrop
import com.bydmate.bricks.photoCacheName
import com.bydmate.bricks.rawCrop
import com.bydmate.bricks.sampleSize
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The folder photos as the slider shows them: cropped and scaled to the brick, in the app's cache dir. */
const val PHOTO_CACHE_DIR = "bricks_photos"

/** At most this many bytes of cached photos per brick; the least recently shown go first. */
internal const val PHOTO_CACHE_MAX_BYTES = 64L * 1024 * 1024

/**
 * The photo slider's cache (Ruling 15): `cacheDir/bricks_photos/<brickId>/<photoCacheName>`. A folder
 * photo is decoded once per target size, off Main: bounds, EXIF orientation, the crop in raw
 * coordinates, a region decode with inSampleSize (never the whole original), rotate, scale, JPEG q88.
 */
object PhotoCache {
    private const val TAG = "BricksPhotos"

    /** The cached picture of [doc] at [target], made once if missing; null on any failure. */
    @Suppress("TooGenericExceptionCaught") // a provider or a decoder may throw anything; every failure is null
    suspend fun prepare(context: Context, brickId: String, treeUri: String, doc: PhotoDoc, target: PxSize): File? =
        withContext(Dispatchers.IO) {
            val dir = brickDir(context, brickId)
            val file = File(dir, photoCacheName(doc.id, doc.modifiedMs, doc.sizeBytes, target.w, target.h))
            if (file.isFile && file.length() > 0) {
                // The last time shown: the order the size bound evicts in.
                file.setLastModified(System.currentTimeMillis())
                return@withContext file
            }
            try {
                dir.mkdirs()
                val uri = DocumentsContract.buildDocumentUriUsingTree(Uri.parse(treeUri), doc.id)
                val bitmap = decode(context.contentResolver, uri, target) ?: return@withContext null
                val tmp = File(dir, file.name + ".tmp")
                try {
                    FileOutputStream(tmp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, PHOTO_JPEG_QUALITY, it) }
                } finally {
                    bitmap.recycle()
                }
                if (!tmp.renameTo(file)) {
                    tmp.delete()
                    return@withContext null
                }
                bound(dir, file)
                file
            } catch (e: Throwable) {
                // OutOfMemoryError included: a broken photo must not take the home down.
                Log.w(TAG, "photo prepare failed: ${e.javaClass.simpleName}")
                null
            }
        }

    /** Deletes the cached files of [brickId] whose names are not in [keep] (stale sizes, changed or removed photos). */
    suspend fun prune(context: Context, brickId: String, keep: Set<String>) = withContext(Dispatchers.IO) {
        brickDir(context, brickId).listFiles()?.forEach { if (it.name !in keep) it.delete() }
        Unit
    }

    /** Deletes the cache dirs of bricks not in [keepIds] (bricks removed from the layout). */
    suspend fun pruneBricks(context: Context, keepIds: Set<String>) = withContext(Dispatchers.IO) {
        val keep = keepIds.map(::dirName).toSet()
        File(context.cacheDir, PHOTO_CACHE_DIR).listFiles()?.forEach { if (it.name !in keep) it.deleteRecursively() }
        Unit
    }

    private fun brickDir(context: Context, brickId: String) = File(File(context.cacheDir, PHOTO_CACHE_DIR), dirName(brickId))

    /** A brick id as a safe file name (ids come from saved JSON). */
    internal fun dirName(brickId: String): String =
        brickId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifEmpty { "_" }

    /** Keeps [dir] under [PHOTO_CACHE_MAX_BYTES]: the least recently shown files go, never [fresh]. */
    private fun bound(dir: File, fresh: File) {
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= PHOTO_CACHE_MAX_BYTES) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= PHOTO_CACHE_MAX_BYTES) break
            if (f == fresh) continue
            total -= f.length()
            f.delete()
        }
    }

    /** The photo at [uri] cropped to [target]'s aspect and scaled to it; null when it cannot be read. */
    private fun decode(cr: ContentResolver, uri: Uri, target: PxSize): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null
        val degrees = exifDegrees(cr, uri)
        val turned = degrees == 90 || degrees == 270
        val display = centerCrop(if (turned) rawH else rawW, if (turned) rawW else rawH, target.w, target.h)
        val raw = rawCrop(display, rawW, rawH, degrees)
        // The target in raw orientation: what the crop is sampled down to before the rotation.
        val sample = if (turned) sampleSize(raw.w, raw.h, target.h, target.w) else sampleSize(raw.w, raw.h, target.w, target.h)
        val region = decodeRegion(cr, uri, raw, sample) ?: decodeWhole(cr, uri, raw, sample) ?: return null
        val rotated = if (degrees == 0) {
            region
        } else {
            val m = Matrix().apply { postRotate(degrees.toFloat()) }
            Bitmap.createBitmap(region, 0, 0, region.width, region.height, m, true).also { if (it !== region) region.recycle() }
        }
        if (rotated.width == target.w && rotated.height == target.h) return rotated
        return Bitmap.createScaledBitmap(rotated, target.w, target.h, true).also { if (it !== rotated) rotated.recycle() }
    }

    /** The clockwise rotation the EXIF orientation asks for (mirrored orientations as their rotation); 0 when none. */
    @Suppress("TooGenericExceptionCaught", "MagicNumber")
    private fun exifDegrees(cr: ContentResolver, uri: Uri): Int = try {
        val o = cr.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
        when (o) {
            ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90
            ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180
            ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270
            else -> 0
        }
    } catch (e: Exception) {
        0
    }

    /** Only the [raw] crop, sampled by [sample]. */
    @Suppress("TooGenericExceptionCaught", "DEPRECATION") // newInstance(InputStream, Boolean): the API 29 form
    private fun decodeRegion(cr: ContentResolver, uri: Uri, raw: CropRect, sample: Int): Bitmap? = try {
        cr.openInputStream(uri)?.use { input ->
            val decoder = BitmapRegionDecoder.newInstance(input, false) ?: return@use null
            try {
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                decoder.decodeRegion(Rect(raw.left, raw.top, raw.left + raw.w, raw.top + raw.h), opts)
            } finally {
                decoder.recycle()
            }
        }
    } catch (e: Exception) {
        Log.w(TAG, "region decode failed: ${e.javaClass.simpleName}")
        null
    }

    /** The fallback: the whole photo sampled by [sample] (never at full size unless it is already small), then the crop. */
    private fun decodeWhole(cr: ContentResolver, uri: Uri, raw: CropRect, sample: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val whole = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val x = (raw.left / sample).coerceIn(0, whole.width - 1)
        val y = (raw.top / sample).coerceIn(0, whole.height - 1)
        val w = (raw.w / sample).coerceIn(1, whole.width - x)
        val h = (raw.h / sample).coerceIn(1, whole.height - y)
        if (x == 0 && y == 0 && w == whole.width && h == whole.height) return whole
        return Bitmap.createBitmap(whole, x, y, w, h).also { if (it !== whole) whole.recycle() }
    }
}
