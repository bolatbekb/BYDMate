package com.bydmate.bricks

import java.security.MessageDigest
import kotlin.math.ceil
import kotlin.math.roundToInt

// Photo slider rules: pure math, no Android types (runs on Android 12: no Java 9+ APIs).

const val PHOTO_HEADROOM = 1.08f
const val PHOTO_SIDE_MAX = 2048
const val MAX_PHOTOS = 200
const val PHOTO_JPEG_QUALITY = 88

data class PhotoSettings(val dirUri: String?, val intervalS: Int)

object PhotoExtra {
    const val DIR = "dir"
    const val INTERVAL = "interval"
    const val DEFAULT_INTERVAL_S = 30
    const val MIN_S = 5
    const val MAX_S = 3600

    fun read(extra: Map<String, String>): PhotoSettings = PhotoSettings(
        dirUri = extra[DIR]?.takeIf { it.isNotBlank() },
        intervalS = extra[INTERVAL]?.toIntOrNull()?.coerceIn(MIN_S, MAX_S) ?: DEFAULT_INTERVAL_S,
    )

    fun withDir(extra: Map<String, String>, uri: String?): Map<String, String> =
        if (uri.isNullOrBlank()) extra - DIR else extra + (DIR to uri)

    fun withInterval(extra: Map<String, String>, seconds: Int): Map<String, String> =
        extra + (INTERVAL to seconds.coerceIn(MIN_S, MAX_S).toString())
}

data class PxSize(val w: Int, val h: Int)
data class CropRect(val left: Int, val top: Int, val w: Int, val h: Int)

fun photoTarget(brickWpx: Int, brickHpx: Int, headroom: Float = PHOTO_HEADROOM, sideMax: Int = PHOTO_SIDE_MAX): PxSize {
    val w = ceil(brickWpx * headroom).toInt().coerceAtLeast(1)
    val h = ceil(brickHpx * headroom).toInt().coerceAtLeast(1)
    val longest = maxOf(w, h)
    if (longest <= sideMax) return PxSize(w, h)
    val k = sideMax.toDouble() / longest
    return if (w >= h) PxSize(sideMax, (h * k).roundToInt().coerceAtLeast(1))
    else PxSize((w * k).roundToInt().coerceAtLeast(1), sideMax)
}

/** For EXIF 90/270 pass the display (rotated) source dimensions here. */
fun centerCrop(srcW: Int, srcH: Int, dstW: Int, dstH: Int): CropRect {
    if (minOf(srcW, srcH, dstW, dstH) <= 0) return CropRect(0, 0, maxOf(srcW, 0), maxOf(srcH, 0))
    // src wider than dst aspect: srcW/srcH > dstW/dstH
    return if (srcW.toLong() * dstH > srcH.toLong() * dstW) {
        val w = (srcH.toDouble() * dstW / dstH).roundToInt().coerceIn(1, srcW)
        CropRect((srcW - w) / 2, 0, w, srcH)
    } else {
        val h = (srcW.toDouble() * dstH / dstW).roundToInt().coerceIn(1, srcH)
        CropRect(0, (srcH - h) / 2, srcW, h)
    }
}

/** A crop in rotated (display) coordinates -> raw (pre-rotation) coordinates; [srcW]/[srcH] are the RAW dimensions. [degrees] is the clockwise rotation to apply for display. */
fun rawCrop(display: CropRect, srcW: Int, srcH: Int, degrees: Int): CropRect = with(display) {
    when (((degrees % 360) + 360) % 360) {
        90 -> CropRect(top, srcH - left - w, h, w)
        270 -> CropRect(srcW - top - h, left, h, w)
        180 -> CropRect(srcW - left - w, srcH - top - h, w, h)
        else -> display
    }
}

fun sampleSize(cropW: Int, cropH: Int, needW: Int, needH: Int): Int {
    if (cropW <= 0 || cropH <= 0) return 1
    val nw = maxOf(needW, 1)
    val nh = maxOf(needH, 1)
    var s = 1
    while (s < (1 shl 30) && cropW / (s * 2) >= nw && cropH / (s * 2) >= nh) s *= 2
    return s
}

/**
 * The whole decode may have at most this many times the target's pixels: ~2× per side, the most a crop sampled
 * by [sampleSize] keeps anyway, so an ordinary photo is never sampled below the brick.
 */
private const val WHOLE_PIXELS_MAX_FACTOR = 4L

/**
 * The fallback's sample for decoding the whole [rawW]×[rawH] picture: at least [cropSample], doubled until the
 * whole picture is at most ~2× the target per side (4× its pixels), so a wide panorama never decodes near full size.
 */
fun wholeSampleSize(rawW: Int, rawH: Int, needW: Int, needH: Int, cropSample: Int): Int {
    val budget = WHOLE_PIXELS_MAX_FACTOR * maxOf(needW, 1) * maxOf(needH, 1)
    var s = maxOf(cropSample, 1)
    while (s < (1 shl 30) && (rawW.toLong() / s) * (rawH.toLong() / s) > budget) s *= 2
    return s
}

fun photoCacheName(docId: String, modifiedMs: Long, sizeBytes: Long, w: Int, h: Int): String {
    val d = MessageDigest.getInstance("SHA-1").digest("$docId|$modifiedMs|$sizeBytes|${w}x$h".toByteArray(Charsets.UTF_8))
    val sb = StringBuilder(44)
    for (b in d) {
        val v = b.toInt() and 0xff
        sb.append("0123456789abcdef"[v shr 4]).append("0123456789abcdef"[v and 15])
    }
    return sb.append(".jpg").toString()
}

private val PHOTO_MIMES = setOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/heif")

fun isPhotoMime(mime: String?): Boolean = mime != null && mime.lowercase() in PHOTO_MIMES

data class PhotoDoc(val id: String, val name: String, val mime: String?, val modifiedMs: Long, val sizeBytes: Long)

fun pickPhotos(docs: List<PhotoDoc>): List<PhotoDoc> =
    docs.filter { isPhotoMime(it.mime) }
        .sortedWith(compareBy<PhotoDoc, String>(String.CASE_INSENSITIVE_ORDER) { it.name }.thenBy { it.id })
        .take(MAX_PHOTOS)
