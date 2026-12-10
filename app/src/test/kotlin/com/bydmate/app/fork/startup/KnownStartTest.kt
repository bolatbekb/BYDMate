package com.bydmate.app.fork.startup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bydmate.app.data.local.LocalePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The start screen is known in the first frame once the setup is done; otherwise the database decides. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class KnownStartTest {
    private lateinit var context: Context

    @Before fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(LocalePreferences.FILE, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun `before the setup the database decides`() = assertNull(knownStart(context))

    @Test fun `after the setup the home opens in the first frame`() {
        LocalePreferences(context).markSetupCompletedMirror()
        assertEquals("dashboard", knownStart(context))
    }
}
