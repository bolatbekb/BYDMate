package com.bydmate.app.fork.cells.coolant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoolantViewModelTest {
    private class FakeReader : CoolantReader {
        var calls = 0
        override suspend fun readC(): Int? { calls++; return 80 }
    }

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `no polling while not visible`() = runTest {
        val reader = FakeReader()
        val vm = CoolantViewModel(CoolantTemps(reader, flowOf(false), backgroundScope))
        val job = backgroundScope.launch { vm.tempC.collect {} }
        runCurrent(); advanceTimeBy(20_000)
        assertEquals(0, reader.calls)
        job.cancel()
    }

    @Test fun `polls every 5 s while visible`() = runTest {
        val reader = FakeReader()
        val vm = CoolantViewModel(CoolantTemps(reader, flowOf(true), backgroundScope))
        backgroundScope.launch { vm.tempC.collect {} }
        runCurrent(); advanceTimeBy(9_999)
        assertEquals(2, reader.calls)
        advanceTimeBy(2)
        assertEquals(3, reader.calls)
    }
}
