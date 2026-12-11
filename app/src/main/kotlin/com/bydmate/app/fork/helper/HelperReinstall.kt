package com.bydmate.app.fork.helper

import android.content.Context
import android.content.SharedPreferences

/**
 * fork: one helper respawn per APK install, even with the same versionCode (car 2026-12-10: a local test build
 * reinstalled with an unchanged versionCode kept the old helper running, so the helper-side fixes never ran).
 * HelperBootstrap reuses a running helper whose version matches; this adds «and it was spawned for this very install».
 */
internal object HelperReinstall {
    /** The install ([android.content.pm.PackageInfo.lastUpdateTime]) the running helper was spawned for or handled at. */
    private const val KEY = "fork_helper_install_time"

    /**
     * Whether a helper with the right version must still be respawned once: the APK was (re)installed after it was
     * spawned — or it was spawned by a build without this mark. Marks the install handled either way, so a failed
     * respawn falls back to the running helper instead of retrying on every call.
     */
    fun takeRespawn(context: Context, prefs: SharedPreferences): Boolean {
        val install = installTime(context) ?: return false
        if (prefs.getLong(KEY, -1L) == install) return false
        prefs.edit().putLong(KEY, install).apply()
        return true
    }

    /** A helper was spawned for the current install. */
    fun markSpawned(context: Context, prefs: SharedPreferences) {
        installTime(context)?.let { prefs.edit().putLong(KEY, it).apply() }
    }

    private fun installTime(context: Context): Long? =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrNull()
}
