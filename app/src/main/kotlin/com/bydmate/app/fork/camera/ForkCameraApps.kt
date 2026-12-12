package com.bydmate.app.fork.camera

/**
 * Every camera screen of the car (2026-12-12): BYD's own camera app in any of its windows (reverse, the front cameras
 * popping up near an obstacle, 360°, parking), and Huawei's AVM on the Huawei cockpit of a Leopard 8 — whose package is
 * Huawei's maps too, so only its AVM window counts. The author's camera monitor adds it to its flag through one marked
 * line; the floating widget hides by that flag and the map tile keeps the navigator off the main screen. fork-local.
 */
object ForkCameraApps {
    /** Whether [pkg] with window [cls] (null when not known) is a camera screen. */
    fun isCamera(pkg: String?, cls: String?): Boolean = when (pkg) {
        BYD_CAMERAS -> true
        HUAWEI_MAPS -> cls?.substringAfterLast('.') == HUAWEI_AVM_ACTIVITY
        else -> false
    }

    private const val BYD_CAMERAS = "com.byd.avc"
    private const val HUAWEI_MAPS = "com.huawei.maps.car.app"
    private const val HUAWEI_AVM_ACTIVITY = "AvmActivity"
}
