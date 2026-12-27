package com.bydmate.app.fork.split

import com.bydmate.app.data.vehicle.FreeformLaunchResult
import com.bydmate.app.data.vehicle.HelperClient
import com.bydmate.app.data.vehicle.SplitTaskState
import com.bydmate.app.helper.HelperBinderProtocol
import com.bydmate.app.split.PaneTypePolicy
import com.bydmate.app.split.SplitBackdrop
import com.bydmate.app.split.SplitPair
import com.bydmate.app.split.SplitPreferences
import com.bydmate.app.split.SplitSessionManager
import com.bydmate.app.split.SplitSide
import com.bydmate.app.split.boundsFor
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SplitKeepAliveTest {
    private class Prefs : SplitPreferences {
        private var saved: SplitPair? = null
        override fun getLastPair(): SplitPair? = saved
        override fun saveLastPair(pair: SplitPair) { saved = pair }
        override fun clearLastPair() { saved = null }
        override fun isFeatureEnabled(): Boolean = true
        override fun setFeatureEnabled(enabled: Boolean) = Unit
    }

    private class Backdrop : SplitBackdrop {
        override suspend fun show(): Boolean = true
        override fun hide() = Unit
    }

    @Test fun `navigators are protected, other apps are not`() {
        assertTrue(SplitKeepAlive.protects("ru.yandex.yandexnavi"))
        assertTrue(SplitKeepAlive.protects("ru.yandex.yandexmaps"))
        assertTrue(SplitKeepAlive.protects("app.organicmaps"))
        assertTrue(SplitKeepAlive.protects("com.waze"))
        assertFalse(SplitKeepAlive.protects("app.yamusic.car"))
        assertFalse(SplitKeepAlive.protects("ru.yandex.music"))
    }

    @Test fun `a navigator whose window will not turn freeform is not force-stopped, the music app still is`() = runTest {
        val navi = "ru.yandex.yandexnavi"
        val music = "app.yamusic.car"
        val helper = mockk<HelperClient>(relaxed = true)
        val (wide, narrow) = boundsFor(SplitSide.RIGHT)
        // Both tasks fullscreen; the gentle flip never lands (the car's recents fallback).
        coEvery { helper.getTaskState(navi, any(), any()) } returnsMany listOf(
            SplitTaskState(10, 1, 0, 0, 1920, 1080),
            SplitTaskState(10, 1, 0, 0, 1920, 1080),
            SplitTaskState(10, 5, wide.left, wide.top, wide.right, wide.bottom),
        )
        coEvery { helper.getTaskState(music, any(), any()) } returnsMany listOf(
            SplitTaskState(11, 1, 0, 0, 1920, 1080),
            SplitTaskState(11, 1, 0, 0, 1920, 1080),
            SplitTaskState(11, 5, narrow.left, narrow.top, narrow.right, narrow.bottom),
        )
        coEvery { helper.forceStop(any()) } returns true
        coEvery { helper.launchFreeform(any(), any(), any(), any(), any(), any(), any()) } returns FreeformLaunchResult.OK

        val mgr = SplitSessionManager(
            helper, Prefs(), Backdrop(), backgroundScope, 60_000,
            paneTypePolicy = PaneTypePolicy("BYD/Leopard3/eng.build.20260106:12/user/release-keys"),
        )
        mgr.start(SplitPair(music, navi, SplitSide.RIGHT))

        coVerify(exactly = 0) { helper.forceStop(navi) }
        coVerify { helper.forceStop(music) }
        coVerify { helper.launchFreeform(navi, any(), any(), any(), any(), any(), HelperBinderProtocol.PANE_TYPE_STANDARD) }
    }
}
