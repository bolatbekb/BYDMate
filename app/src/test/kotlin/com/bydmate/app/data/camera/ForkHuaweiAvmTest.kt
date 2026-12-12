package com.bydmate.app.data.camera

import android.content.ComponentName
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * fork (2026-12-12): a Leopard 8 shows its cameras in Huawei's AVM (com.huawei.maps.car.app/.activity.AvmActivity),
 * not in com.byd.avc; the camera flag (the widget hides by it, the map tile keeps the navigator off the main screen by
 * it) must follow it — by the window, as the package is Huawei's maps too.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class ForkHuaweiAvmTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val monitor = CameraStateMonitor(context)

    @Before fun registerActivities() {
        val pm = shadowOf(context.packageManager)
        pm.addActivityIfNotPresent(ComponentName(HUAWEI, AVM))
        pm.addActivityIfNotPresent(ComponentName(HUAWEI, MAPS))
    }

    @Test fun `the Huawei AVM window is a camera`() {
        monitor.onForegroundHint(HUAWEI, AVM)
        assertTrue(monitor.active.value)
    }

    @Test fun `Huawei maps are not a camera`() {
        monitor.onForegroundHint(HUAWEI, MAPS)
        assertFalse(monitor.active.value)
    }

    @Test fun `a poll of the AVM window is a camera too`() {
        monitor.onPolled(HUAWEI, System.currentTimeMillis(), AVM)
        monitor.publish()
        assertTrue(monitor.active.value)
    }

    private companion object {
        const val HUAWEI = "com.huawei.maps.car.app"
        const val AVM = "com.huawei.maps.car.app.activity.AvmActivity"
        const val MAPS = "com.huawei.maps.car.app.activity.MainActivity"
    }
}
