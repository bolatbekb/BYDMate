package com.bydmate.app.fork.alerts

import com.bydmate.app.fork.alerts.source.VolumeInfo
import com.bydmate.app.fork.alerts.source.mergeVolumes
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
}
