package com.bydmate.app.ui.home.bricks

import com.bydmate.app.fork.bricks.photos.FolderListing
import com.bydmate.app.ui.home.graphite.GALLERY_PHOTOS
import com.bydmate.bricks.PhotoDoc
import com.bydmate.bricks.PhotoSettings
import org.junit.Assert.assertEquals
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
}
