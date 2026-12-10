package com.bydmate.app.fork.trips

/** One fixed boot for tests that do not care about the cycle: the same clocks on every tick. */
internal val TEST_BOOT = BootInfo(bootCount = 7, elapsedMs = 0L, sleepMs = 0L)
