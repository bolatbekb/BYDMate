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
import com.bydmate.bricks.wholeSampleSize
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The folder photos as the slider shows them: cropped and scaled to the brick, in the app's cache dir. */
const val PHOTO_CACHE_DIR = "bricks_photos"

/** At most this many bytes of cached photos per brick; the least recently shown go first. */
internal const val PHOTO_CACHE_MAX_BYTES = 64L * 1024 * 1024

/** All the bricks' photo caches together stay under this many bytes; the least recently shown go first. */
internal const val PHOTO_CACHE_TOTAL_MAX_BYTES = 192L * 1024 * 1024

/**
 * The EXIF orientation [o] as the clockwise rotation to apply and whether the raw picture is flipped
 * horizontally first: 2, 4, 5, 7 are the flip, then 0, 180, 270, 90; an unknown value is (0, false).
 */
@Suppress("MagicNumber") // the EXIF orientation codes 1…8
internal fun exifTurn(o: Int): Pair<Int, Boolean> = when (o) {
    2 -> 0 to true
    3 -> 180 to false
    4 -> 180 to true
    5 -> 270 to true
    6 -> 90 to false
    7 -> 90 to true
    8 -> 270 to false
    else -> 0 to false
}

/**
 * The photo slider's cache (Ruling 15): `cacheDir/bricks_photos/<brickId>/<photoCacheName>`. A folder
 * photo is decoded once per target size, off Main: bounds, EXIF orientation, the crop in raw
 * coordinates, a region decode with inSampleSize (never the whole original), rotate, scale, JPEG q88.
 */
@Suppress("TooManyFunctions") // the photo cache: prepare, prune, bound and the decode steps behind them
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
                // A file of its own per write: two previews of one brick may make the same photo at once.
                val tmp = File.createTempFile(file.name, ".tmp", dir)
                var written = false
                try {
                    FileOutputStream(tmp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, PHOTO_JPEG_QUALITY, it) }
                    written = tmp.renameTo(file)
                } finally {
                    bitmap.recycle()
                    if (!written) tmp.delete()
                }
                if (!written) return@withContext null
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
        val root = File(context.cacheDir, PHOTO_CACHE_DIR)
        root.listFiles()?.forEach { if (it.name !in keep) it.deleteRecursively() }
        // The whole cache's bound, across the bricks.
        val files = root.listFiles()?.flatMap { it.listFiles()?.filter(File::isFile).orEmpty() }.orEmpty()
        var total = files.sumOf { it.length() }
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= PHOTO_CACHE_TOTAL_MAX_BYTES) break
            total -= f.length()
            f.delete()
        }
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
        for (f in files.sortedBy { it.lastModified() }.filter { it != fresh }) {
            if (total <= PHOTO_CACHE_MAX_BYTES) break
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
        val (degrees, mirrored) = exifOrientation(cr, uri)
        val turned = degrees == 90 || degrees == 270
        val raw = rawCropOf(rawW, rawH, degrees, mirrored, target)
        // The target in raw orientation: what the crop is sampled down to before the rotation.
        val sample = if (turned) sampleSize(raw.w, raw.h, target.h, target.w) else sampleSize(raw.w, raw.h, target.w, target.h)
        val region = decodeRegion(cr, uri, raw, sample)
            ?: decodeWhole(cr, uri, raw, wholeSampleSize(rawW, rawH, target.w, target.h, sample))
            ?: return null
        val rotated = turnBitmap(region, degrees, mirrored)
        if (rotated.width == target.w && rotated.height == target.h) return rotated
        return Bitmap.createScaledBitmap(rotated, target.w, target.h, true).also { if (it !== rotated) rotated.recycle() }
    }

    /** The target-aspect crop of the display picture, in the raw picture's coordinates. */
    private fun rawCropOf(rawW: Int, rawH: Int, degrees: Int, mirrored: Boolean, target: PxSize): CropRect {
        val turned = degrees == 90 || degrees == 270
        val display = centerCrop(if (turned) rawH else rawW, if (turned) rawW else rawH, target.w, target.h)
        // In the flipped picture's coordinates, then back across the flip.
        val flippedCrop = rawCrop(display, rawW, rawH, degrees)
        return if (mirrored) flippedCrop.copy(left = rawW - flippedCrop.left - flippedCrop.w) else flippedCrop
    }

    /** [region] turned clockwise by [degrees] after an optional horizontal flip (a mirrored orientation). */
    private fun turnBitmap(region: Bitmap, degrees: Int, mirrored: Boolean): Bitmap {
        if (degrees == 0 && !mirrored) return region
        val m = Matrix().apply {
            if (mirrored) postScale(-1f, 1f)
            postRotate(degrees.toFloat())
        }
        return Bitmap.createBitmap(region, 0, 0, region.width, region.height, m, true).also { if (it !== region) region.recycle() }
    }

    /**
     * The EXIF orientation as a clockwise rotation and whether the raw picture is first flipped horizontally
     * (2, 4, 5, 7: flip, then 0, 180, 270, 90); (0, false) when there is none.
     */
    @Suppress("TooGenericExceptionCaught")
    private fun exifOrientation(cr: ContentResolver, uri: Uri): Pair<Int, Boolean> = try {
        val o = cr.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
        exifTurn(o ?: ExifInterface.ORIENTATION_NORMAL)
    } catch (e: Exception) {
        Log.w(TAG, "exif read failed: ${e.javaClass.simpleName}")
        0 to false
    }

    /** Only the [raw] crop, sampled by [sample]. */
    @Suppress("TooGenericExceptionCaught")
    private fun decodeRegion(cr: ContentResolver, uri: Uri, raw: CropRect, sample: Int): Bitmap? = try {
        cr.openInputStream(uri)?.use { input -> regionOf(input, raw, sample) }
    } catch (e: Exception) {
        Log.w(TAG, "region decode failed: ${e.javaClass.simpleName}")
        null
    }

    @Suppress("DEPRECATION") // newInstance(InputStream, Boolean): the API 29 form
    private fun regionOf(input: InputStream, raw: CropRect, sample: Int): Bitmap? {
        val decoder = BitmapRegionDecoder.newInstance(input, false) ?: return null
        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            decoder.decodeRegion(Rect(raw.left, raw.top, raw.left + raw.w, raw.top + raw.h), opts)
        } finally {
            decoder.recycle()
        }
    }

    /**
     * The fallback: the whole photo sampled by [sample] ([wholeSampleSize]: at most ~2× the brick per side, so a
     * panorama never decodes near full size), then the crop; the caller scales it to the brick.
     */
    private fun decodeWhole(cr: ContentResolver, uri: Uri, raw: CropRect, sample: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val whole = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val x = (raw.left / sample).coerceIn(0, whole.width - 1)
        val y = (raw.top / sample).coerceIn(0, whole.height - 1)
        val w = (raw.w / sample).coerceIn(1, whole.width - x)
        val h = (raw.h / sample).coerceIn(1, whole.height - y)
        if (CropRect(x, y, w, h) == CropRect(0, 0, whole.width, whole.height)) return whole
        return Bitmap.createBitmap(whole, x, y, w, h).also { if (it !== whole) whole.recycle() }
    }
}
