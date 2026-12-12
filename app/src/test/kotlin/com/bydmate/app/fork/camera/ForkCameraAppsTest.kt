package com.bydmate.app.fork.camera

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** fork (2026-12-12): every camera screen — BYD's own app, and Huawei's AVM on the Huawei cockpit of a Leopard 8. */
class ForkCameraAppsTest {
    @Test fun bydCamerasInAnyWindow() {
        assertTrue(ForkCameraApps.isCamera("com.byd.avc", "com.byd.avc.AutoVideoActivity"))
        assertTrue(ForkCameraApps.isCamera("com.byd.avc", null))
    }

    @Test fun huaweiAvmButNotHuaweiMaps() {
        assertTrue(ForkCameraApps.isCamera(HUAWEI, "com.huawei.maps.car.app.activity.AvmActivity"))
        assertFalse("Huawei's maps share the package", ForkCameraApps.isCamera(HUAWEI, "com.huawei.maps.car.app.activity.MainActivity"))
        assertFalse("no window known: not a camera", ForkCameraApps.isCamera(HUAWEI, null))
    }

    @Test fun otherAppsAreNot() {
        assertFalse(ForkCameraApps.isCamera("ru.yandex.yandexnavi", "ru.yandex.yandexnavi.core.NavigatorActivity"))
        assertFalse(ForkCameraApps.isCamera(null, null))
    }

    private companion object {
        const val HUAWEI = "com.huawei.maps.car.app"
    }
}
