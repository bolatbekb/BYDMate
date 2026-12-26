package com.bydmate.app.fork.automation

import android.content.Context

// fork: voice query — minimum versions of the apps the voice-query actions talk to.

private val VERSION_HEAD = Regex("^[vV]?(\\d+(?:\\.\\d+)*)")

/** The leading dotted numbers of [version] ("0.3.8-nightly" → [0, 3, 8]); null when there are none. */
private fun versionParts(version: String?): List<Long>? {
    val head = version?.trim()?.let { VERSION_HEAD.find(it) }?.groupValues?.get(1) ?: return null
    val parts = head.split('.').map { it.toLongOrNull() ?: return null }
    return parts
}

/** [installed] is [min] or newer; suffixes after the numbers are ignored; null or garbage is false. */
fun isVersionAtLeast(installed: String?, min: String): Boolean {
    val have = versionParts(installed) ?: return false
    val need = versionParts(min) ?: return false
    for (i in 0 until maxOf(have.size, need.size)) {
        val a = have.getOrElse(i) { 0L }
        val b = need.getOrElse(i) { 0L }
        if (a != b) return a > b
    }
    return true
}

/** The installed version to name in «обновите» when it reads as older than [min]; else null. */
fun outdatedVersion(installed: String?, min: String): String? =
    installed?.trim()?.takeIf { versionParts(it) != null && !isVersionAtLeast(it, min) }

/** versionName of [pkg], or null when it is not installed or unreadable. */
fun installedVersion(context: Context, pkg: String): String? =
    runCatching { context.packageManager.getPackageInfo(pkg, 0).versionName }.getOrNull()
