package com.bydmate.app.ui.home.bricks

import com.bydmate.app.fork.bricks.photos.FolderListing
import com.bydmate.app.fork.bricks.photos.exifTurn
import com.bydmate.app.ui.home.graphite.GALLERY_PHOTOS
import com.bydmate.bricks.PhotoDoc
import com.bydmate.bricks.PhotoSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoSliderTest {
    private val doc = PhotoDoc("d", "a.jpg", "image/jpeg", 1, 1)

    @Test fun folderFallback() {
        assertEquals(SlideSource.Builtin, slideSource(PhotoSettings(null, 30), FolderListing.Ok(listOf(doc))))
        assertEquals(SlideSource.Builtin, slideSource(PhotoSettings("content://t", 30), FolderListing.Empty))
        assertEquals(SlideSource.Builtin, slideSource(PhotoSettings("content://t", 30), FolderListing.NoAccess))
        assertEquals(SlideSource.Builtin, slideSource(PhotoSettings("content://t", 30), null))
        assertEquals(SlideSource.Folder("content://t", listOf(doc)), slideSource(PhotoSettings("content://t", 30), FolderListing.Ok(listOf(doc))))
    }

    @Test fun cycles() {
        assertEquals(1, nextIndex(0, 5))
        assertEquals(0, nextIndex(4, 5))
        assertEquals(0, nextIndex(0, 1))
        assertEquals(0, nextIndex(3, 0))
    }

    @Test fun builtinsAreTheGallerys() = assertEquals(5, GALLERY_PHOTOS.size)

    @Test fun changedFolderIgnoresOldListing() {
        val ok = FolderListing.Ok(listOf(doc))
        assertNull(listingFor("content://new", DirListing("content://old", ok)))
        assertNull(listingFor(null, DirListing("content://old", ok)))
        assertNull(listingFor("content://new", null))
        assertEquals(ok, listingFor("content://new", DirListing("content://new", ok)))
        // So a new folder is never paired with the old folder's photos.
        assertEquals(SlideSource.Builtin, slideSource(PhotoSettings("content://new", 30), listingFor("content://new", DirListing("content://old", ok))))
    }

    @Test fun exifMirrors() {
        assertEquals(0 to false, exifTurn(1))
        assertEquals(0 to true, exifTurn(2))
        assertEquals(180 to false, exifTurn(3))
        assertEquals(180 to true, exifTurn(4))
        assertEquals(270 to true, exifTurn(5))
        assertEquals(90 to false, exifTurn(6))
        assertEquals(90 to true, exifTurn(7))
        assertEquals(270 to false, exifTurn(8))
        assertEquals(0 to false, exifTurn(0))
    }
}
