package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotosTest {
    @Test fun settingsReadAndClamp() {
        assertEquals(PhotoSettings(null, 30), PhotoExtra.read(emptyMap()))
        assertEquals(5, PhotoExtra.read(mapOf("interval" to "2")).intervalS); assertEquals(3600, PhotoExtra.read(mapOf("interval" to "99999")).intervalS)
        assertEquals(30, PhotoExtra.read(mapOf("interval" to "abc")).intervalS); assertNull(PhotoExtra.read(mapOf("dir" to "")).dirUri)
        assertEquals(mapOf("interval" to "5"), PhotoExtra.withInterval(emptyMap(), 1))
        assertEquals(mapOf("x" to "1"), PhotoExtra.withDir(mapOf("x" to "1", "dir" to "content://a"), null))
    }
    @Test fun intervalClamped() = assertEquals(listOf(5, 5, 30, 3600), listOf(-1, 5, 30, 4000).map { PhotoExtra.read(PhotoExtra.withInterval(emptyMap(), it)).intervalS })
    @Test fun targetCapped() {
        assertEquals(PxSize(1080, 648), photoTarget(1000, 600)); assertEquals(PxSize(2048, 1311), photoTarget(2500, 1600))
    }
    @Test fun cropCentered() {
        assertEquals(CropRect(0, 300, 4000, 2400), centerCrop(4000, 3000, 1080, 648))
        assertEquals(CropRect(0, 500, 3000, 3000), centerCrop(3000, 4000, 1080, 1080))
        assertEquals(CropRect(636, 0, 648, 1080), centerCrop(1920, 1080, 600, 1000))
    }
    @Test fun rotatedCropMapsToRaw() {
        assertEquals(CropRect(0, 300, 4000, 2400), rawCrop(CropRect(0, 300, 4000, 2400), 4000, 3000, 0))
        assertEquals(CropRect(500, 0, 3000, 3000), rawCrop(CropRect(0, 500, 3000, 3000), 4000, 3000, 90))
        assertEquals(CropRect(500, 0, 3000, 3000), rawCrop(CropRect(0, 500, 3000, 3000), 4000, 3000, 270))
        assertEquals(CropRect(0, 300, 4000, 2400), rawCrop(CropRect(0, 300, 4000, 2400), 4000, 3000, 180))
        assertEquals(CropRect(100, 3000 - 50 - 400, 200, 400), rawCrop(CropRect(50, 100, 400, 200), 4000, 3000, 90))
    }
    @Test fun sampleSizeForCrop() {
        assertEquals(2, sampleSize(4000, 2400, 1080, 648)); assertEquals(4, sampleSize(8000, 6000, 1080, 648)); assertEquals(1, sampleSize(800, 600, 1080, 648))
    }
    @Test fun cacheNameChangesWithFileAndSize() {
        val a = photoCacheName("doc:1", 1_700_000_000_000, 12_345, 1080, 648)
        assertEquals(44, a.length); assertTrue(a.endsWith(".jpg")); assertEquals(a, photoCacheName("doc:1", 1_700_000_000_000, 12_345, 1080, 648))
        assertNotEquals(a, photoCacheName("doc:1", 1_700_000_000_000, 12_345, 1080, 649))
        assertNotEquals(a, photoCacheName("doc:1", 1_700_000_000_001, 12_345, 1080, 648))
        assertNotEquals(a, photoCacheName("doc:1", 1_700_000_000_000, 12_346, 1080, 648))
    }
    @Test fun mimes() {
        assertEquals(listOf(true, true, true, true, true, false, false, false),
            listOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/heif", "image/gif", "video/mp4", null).map(::isPhotoMime))
    }
    @Test fun pickPhotosFiltersSortsCaps() {
        val docs = (0 until 205).map { PhotoDoc("d$it", "img_%03d.jpg".format(204 - it), "image/jpeg", 0, 1) } + PhotoDoc("g", "a.gif", "image/gif", 0, 1)
        val p = pickPhotos(docs)
        assertEquals(200, p.size); assertEquals("img_000.jpg", p.first().name); assertTrue(p.none { it.mime == "image/gif" })
    }
    @Test fun wholeSampleCapsPanoramaPixels() {
        // a 20000×2000 panorama for a 1080×648 brick: the crop alone samples 2, the whole picture would be 10 MP
        val crop = sampleSize(3333, 2000, 1080, 648)
        assertEquals(2, crop)
        val s = wholeSampleSize(20000, 2000, 1080, 648, crop)
        assertTrue((20000L / s) * (2000L / s) <= 4L * 1080 * 648)
        assertEquals(4, s)
        assertEquals(8, wholeSampleSize(40000, 4000, 1080, 648, 4))
        // an ordinary photo keeps the crop's sample
        assertEquals(2, wholeSampleSize(4000, 2400, 1080, 648, 2))
        assertEquals(1, wholeSampleSize(800, 600, 1080, 648, 1))
        wholeSampleSize(100, 100, 0, 0, 4).let { assertTrue(it >= 4 && (it and (it - 1)) == 0) }
    }

    @Test fun sampleSizeDegenerate() {
        for (n in listOf(0, -5)) { val r = sampleSize(4000, 2400, n, n); assertTrue(r >= 1 && (r and (r - 1)) == 0) }
        assertEquals(1, sampleSize(0, 100, 10, 10)); assertEquals(1, sampleSize(100, -1, 10, 10))
    }
    @Test fun extraCases() {
        assertEquals(CropRect(4000 - 100 - 200, 50, 200, 400), rawCrop(CropRect(50, 100, 400, 200), 4000, 3000, 270))
        assertEquals(CropRect(0, 499, 1, 1), centerCrop(1, 1000, 100, 100))
        assertEquals(PxSize(1, 1), photoTarget(0, 0))
        assertNull(PhotoExtra.read(mapOf("dir" to "  ")).dirUri)
        assertEquals(emptyMap<String, String>(), PhotoExtra.withDir(mapOf("dir" to "x"), " "))
    }
}
