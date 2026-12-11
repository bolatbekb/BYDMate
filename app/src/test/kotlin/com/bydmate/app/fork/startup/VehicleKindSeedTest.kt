package com.bydmate.app.fork.startup

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.data.nativestack.VehicleKindMonitor
import com.bydmate.app.data.repository.SettingsRepository
import com.bydmate.app.data.vehicle.HelperClient
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The car type of the last run is known in the first frame; the cache and the car still have the last word. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class VehicleKindSeedTest {

    private lateinit var prefs: SharedPreferences
    private val room = mutableMapOf<String, String>()
    private val settings: SettingsRepository = mockk<SettingsRepository>().also { s ->
        val key = slot<String>()
        val default = slot<String>()
        coEvery { s.getString(capture(key), capture(default)) } answers { room[key.captured] ?: default.captured }
        val map = slot<Map<String, String>>()
        coEvery { s.setStrings(capture(map)) } answers { room.putAll(map.captured) }
    }
    private val hybridReply = listOf(0 to 3812, 0 to 9240, 0 to 54)

    @Before fun setup() {
        prefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("fork_vehicle_kind", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
    }

    @After fun reset() = VehicleKindSeed.init(null as SharedPreferences?)

    private fun helper(vararg replies: List<Pair<Int, Int>>?): HelperClient = mockk<HelperClient>().also {
        coEvery { it.readBatch(VehicleKindMonitor.ITEMS) } returnsMany replies.toList()
    }

    @Test fun `the first run starts UNKNOWN, as before`() {
        VehicleKindSeed.init(prefs)
        assertEquals(VehicleKind.UNKNOWN, VehicleKindMonitor(settings, helper()).kind.value)
    }

    @Test fun `a type the car confirmed is the next run's first value, before any read`() = runTest {
        VehicleKindSeed.init(prefs)
        val first = VehicleKindMonitor(settings, helper(hybridReply, hybridReply))
        first.onServiceStart(0L)
        first.claimProbe(10_000L)
        first.probe(10_000L)
        assertEquals(VehicleKind.HYBRID, first.kind.value)

        VehicleKindSeed.init(prefs) // the next process
        assertEquals(VehicleKind.HYBRID, VehicleKindMonitor(settings, helper()).kind.value)
    }

    @Test fun `the cache replaces a seed that differs from it`() = runTest {
        prefs.edit().putString("kind", "HYBRID").commit()
        room[SettingsRepository.KEY_VEHICLE_KIND] = "EV"
        VehicleKindSeed.init(prefs)
        val monitor = VehicleKindMonitor(settings, helper())
        assertEquals(VehicleKind.HYBRID, monitor.kind.value)

        monitor.awaitCache()

        assertEquals(VehicleKind.EV, monitor.kind.value)
    }

    @Test fun `the cache never replaces a confirmation of this run`() = runTest {
        room[SettingsRepository.KEY_VEHICLE_KIND] = "EV"
        VehicleKindSeed.init(prefs)
        val monitor = VehicleKindMonitor(settings, helper(hybridReply, hybridReply))
        monitor.claimProbe(0L)
        monitor.probe(0L)
        monitor.claimProbe(10_000L)
        monitor.probe(10_000L)

        monitor.awaitCache()

        assertEquals(VehicleKind.HYBRID, monitor.kind.value)
    }

    @Test fun `the cache does not write the seed`() = runTest {
        room[SettingsRepository.KEY_VEHICLE_KIND] = "HYBRID"
        VehicleKindSeed.init(prefs)
        VehicleKindMonitor(settings, helper()).awaitCache()
        assertEquals(null, prefs.getString("kind", null))
    }
}
