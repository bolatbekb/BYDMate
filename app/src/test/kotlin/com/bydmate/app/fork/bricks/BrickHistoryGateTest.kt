package com.bydmate.app.fork.bricks

import kotlinx.coroutines.Job
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrickHistoryGateTest {
    @Test fun restartGate() {
        assertTrue(needsStart(null)); assertTrue(needsStart(Job().apply { cancel() })); assertFalse(needsStart(Job()))
    }
}
