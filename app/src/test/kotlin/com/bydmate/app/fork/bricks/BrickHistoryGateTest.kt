package com.bydmate.app.fork.bricks

import com.bydmate.app.fork.bricks.BrickHistory.retryingHistory
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrickHistoryGateTest {
    @Test fun restartGate() {
        assertTrue(needsStart(null)); assertTrue(needsStart(Job().apply { cancel() })); assertFalse(needsStart(Job()))
    }

    @Test fun failedSourceIsRetriedWithoutWaitingForTrack() = runTest {
        var attempts = 0
        val f = flow {
            attempts++
            if (attempts < 3) throw IOException("source")
            emit(attempts)
        }
        assertEquals(listOf(3), f.retryingHistory().toList())
        assertEquals(3, attempts)
    }

    @Test fun cancellationIsNotRetried() = runTest {
        var attempts = 0
        val f = flow<Int> {
            attempts++
            throw CancellationException("stop")
        }
        assertTrue(runCatching { f.retryingHistory().toList() }.exceptionOrNull() is CancellationException)
        assertEquals(1, attempts)
    }
}
