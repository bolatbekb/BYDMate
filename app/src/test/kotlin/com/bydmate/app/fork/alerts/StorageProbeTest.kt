package com.bydmate.app.fork.alerts

import com.bydmate.app.fork.alerts.source.VolumeInfo
import com.bydmate.app.fork.alerts.source.mergeVolumes
import com.bydmate.app.fork.alerts.source.volumeId
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageProbeTest {

    private fun vol(id: String, free: Long = 1) = VolumeInfo(id, id, removable(id), totalBytes = 100, freeBytes = free)
    private fun removable(id: String) = id != "primary"

    @Test fun `fallback fills only volumes the primary path missed`() {
        val primary = listOf(vol("primary"), vol("ABCD-1234"))
        val fallback = listOf(vol("primary", free = 50), vol("EF01-2345"))
        assertEquals(listOf(vol("primary"), vol("ABCD-1234"), vol("EF01-2345")), mergeVolumes(primary, fallback))
    }

    @Test fun `same id from both paths appears once`() {
        val merged = mergeVolumes(listOf(vol("ABCD-1234")), listOf(vol("ABCD-1234", free = 7)))
        assertEquals(listOf(vol("ABCD-1234")), merged)
    }

    @Test fun `volume without uuid from both paths appears once`() {
        val root = "/storage/usb0"
        val fromList = volumeId(uuid = null, isPrimary = false, root = root, path = root)
        val fromFilesDir = volumeId(uuid = null, isPrimary = false, root = root, path = "$root/Android/data/app/files")
        assertEquals(fromList, fromFilesDir)
        val merged = mergeVolumes(
            listOf(VolumeInfo(fromList, "USB", true, totalBytes = 100, freeBytes = 1)),
            listOf(VolumeInfo(fromFilesDir, "USB", true, totalBytes = 100, freeBytes = 2)),
        )
        assertEquals(1, merged.size)
    }

    @Test fun `uuid and primary win over the path`() {
        assertEquals("ABCD-1234", volumeId("ABCD-1234", isPrimary = false, root = "/storage/ABCD-1234", path = "/x"))
        assertEquals("primary", volumeId(null, isPrimary = true, root = "/storage/emulated/0", path = "/x"))
        assertEquals("/x", volumeId(null, isPrimary = false, root = null, path = "/x"))
    }
}
