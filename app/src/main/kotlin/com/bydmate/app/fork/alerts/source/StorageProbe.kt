package com.bydmate.app.fork.alerts.source

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.util.Log
import androidx.annotation.RequiresApi
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One mounted volume as the alert needs it: a stable [id], a human [label] (the system description,
 * e.g. «Внутренняя память» or the card's name), whether it is [isRemovable] (a card — the dashcam's
 * when the head unit says so), and its size and free space in bytes.
 */
data class VolumeInfo(
    val id: String,
    val label: String,
    val isRemovable: Boolean,
    val totalBytes: Long,
    val freeBytes: Long,
) {
    /** Free space as a percentage of the total; 0 when the total is unknown. */
    val freePercent: Double get() = if (totalBytes > 0) freeBytes.toDouble() / totalBytes * PERCENT else 0.0

    private companion object {
        const val PERCENT = 100.0
    }
}

/** Lists the mounted volumes. A seam so the source can be tested without the framework. */
interface StorageProbe {
    fun volumes(): List<VolumeInfo>
}

/**
 * Reads the real volumes. On API 30+ it takes the system's list ([StorageManager.getStorageVolumes]),
 * keeps the mounted ones (read-write or read-only) and measures each one's root with [StatFs]; label,
 * removable flag and id come from the volume itself. [Context.getExternalFilesDirs] (every mounted
 * volume the app can write to, since API 19) stays as the fallback: the only path below API 30, and
 * on 30+ it fills in any volume the first path did not measure ([mergeVolumes]). Every volume is read
 * defensively — one that throws is skipped, never the whole list. The first poll of the process logs
 * one line of what the system listed and what was measured (tag `StorageProbe`).
 */
class AndroidStorageProbe(private val context: Context) : StorageProbe {
    override fun volumes(): List<VolumeInfo> {
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager ?: return emptyList()
        val report = mutableListOf<String>()
        val listed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { sm.storageVolumes }.getOrNull().orEmpty()
        } else {
            emptyList()
        }
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            listed.mapNotNull { v -> runCatching { readVolume(v, report) }.getOrNull() }
        } else {
            emptyList()
        }
        val dirs = runCatching { context.getExternalFilesDirs(null) }.getOrNull().orEmpty().filterNotNull()
        val fallback = dirs.mapNotNull { dir -> runCatching { read(sm, dir) }.getOrNull() }
        val merged = mergeVolumes(primary, fallback)
        logOnce(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) listed.size else dirs.size, primary, merged, report)
        return merged
    }

    /** One system volume on API 30+: measured only when mounted and its root has a size. */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun readVolume(volume: StorageVolume, report: MutableList<String>): VolumeInfo? {
        val state = volume.state
        val mounted = state == Environment.MEDIA_MOUNTED || state == Environment.MEDIA_MOUNTED_READ_ONLY
        val root = if (mounted) volume.directory else null
        val info = root?.let { runCatching { measure(idOf(volume, it.path), labelOf(volume), volume.isRemovable, it.path) }.getOrNull() }
        report += "${labelOf(volume)} removable=${volume.isRemovable} state=$state measured=${info != null}"
        return info
    }

    private fun read(sm: StorageManager, dir: java.io.File): VolumeInfo? {
        val volume = runCatching { sm.getStorageVolume(dir) }.getOrNull()
        return measure(idOf(volume, dir.path), labelOf(volume), volume?.isRemovable ?: false, dir.path)
    }

    private fun measure(id: String, label: String, removable: Boolean, path: String): VolumeInfo? {
        val stat = StatFs(path)
        val total = stat.totalBytes
        if (total <= 0) return null
        return VolumeInfo(id = id, label = label, isRemovable = removable, totalBytes = total, freeBytes = stat.availableBytes)
    }

    /** The same id for the same physical volume from either path: its root, not the measured path. */
    private fun idOf(volume: StorageVolume?, path: String): String {
        val root = if (volume != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { volume.directory?.path }.getOrNull()
        } else {
            null
        }
        return volumeId(volume?.uuid, volume?.isPrimary == true, root, path)
    }

    private fun labelOf(volume: StorageVolume?): String =
        runCatching { volume?.getDescription(context) }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: if (volume?.isRemovable == true) "SD" else "storage"

    private fun logOnce(listed: Int, primary: List<VolumeInfo>, merged: List<VolumeInfo>, report: List<String>) {
        if (!logged.compareAndSet(false, true)) return
        val primaryIds = primary.map { it.id }.toSet()
        val viaFallback = merged.filter { it.id !in primaryIds }
            .map { "${it.label} removable=${it.isRemovable} state=mounted measured=true (files-dir fallback)" }
        runCatching {
            Log.i(TAG, "system listed $listed volume(s), measured ${merged.size}: " + (report + viaFallback).joinToString("; "))
        }
    }

    private companion object {
        const val TAG = "StorageProbe"
        val logged = AtomicBoolean(false)
    }
}

/**
 * The system-list volumes ([primary]) first, then any [fallback] volume whose id the first path did
 * not give; each id once. Pure, so it is unit-tested.
 */
fun mergeVolumes(primary: List<VolumeInfo>, fallback: List<VolumeInfo>): List<VolumeInfo> =
    (primary + fallback).distinctBy { it.id }

/**
 * A volume's stable id: its [uuid], else "primary" for the primary volume, else its [root] directory
 * (API 30+), else the [path] it was measured at. Both enumeration paths go through here, so a volume
 * without a uuid gets one id whether it came from the system list or from the files-dir fallback.
 */
fun volumeId(uuid: String?, isPrimary: Boolean, root: String?, path: String): String =
    uuid ?: if (isPrimary) "primary" else root ?: path
