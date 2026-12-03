package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

class MessagesTest {
    @Test fun `healthy is OK`() = assertEquals(MessagesTone.OK, messagesTone(loading = false, noData = false, severities = emptyList()))

    @Test fun `worst severity wins`() {
        assertEquals(MessagesTone.CRITICAL, messagesTone(false, false, listOf(0, 1, 2)))
        assertEquals(MessagesTone.WARNING, messagesTone(false, false, listOf(1, 0)))
        assertEquals(MessagesTone.INFO, messagesTone(false, false, listOf(0)))
    }

    @Test fun `loading and no data are NO_DATA`() {
        assertEquals(MessagesTone.NO_DATA, messagesTone(loading = true, noData = false, severities = emptyList()))
        assertEquals(MessagesTone.NO_DATA, messagesTone(loading = false, noData = true, severities = emptyList()))
        assertEquals(MessagesTone.NO_DATA, messagesTone(loading = true, noData = false, severities = listOf(2)))
    }

    @Test fun `lines by size`() {
        assertEquals(0, messagesLines(BrickSize.C1x1))
        assertEquals(1, messagesLines(BrickSize.C2x1))
        assertEquals(1, messagesLines(BrickSize.C3x1))
        assertEquals(2, messagesLines(BrickSize.S))
        assertEquals(2, messagesLines(BrickSize.C4x2))
        assertEquals(3, messagesLines(BrickSize.C3x3))
        assertEquals(3, messagesLines(BrickSize.M))
        assertEquals(4, messagesLines(BrickSize.C3x4))
        assertEquals(4, messagesLines(BrickSize.C4x4))
        assertEquals(4, messagesLines(BrickSize.L))
    }

    @Test fun `window advances by lines and wraps`() {
        val keys = listOf("a", "b", "c", "d", "e")
        val first = nextWindowStart(keys, "a", 0, 2)
        assertEquals(2, first)
        val second = nextWindowStart(keys, keys[first], first, 2)
        assertEquals(4, second)
        assertEquals(0, nextWindowStart(keys, keys[second], second, 2))
    }

    @Test fun `next index after removal keeps position`() {
        // «c» was on top at 2 and cleared: «d» slid into its place and is shown next, nothing skipped.
        assertEquals(2, nextWindowStart(listOf("a", "b", "d", "e"), "c", 2, 2))
        assertEquals(2, windowStart(listOf("a", "b", "d", "e"), "c", 2, 2))
        // «e» was on top at 4 and cleared: clamped into the shorter list, never past its end.
        assertEquals(3, nextWindowStart(listOf("a", "b", "c", "d"), "e", 4, 2))
        assertEquals(3, windowStart(listOf("a", "b", "c", "d"), "e", 4, 2))
        // A key that stays is followed even when others came in before it.
        assertEquals(3, windowStart(listOf("x", "a", "b", "c", "d"), "c", 2, 2))
        // The top key is unknown and nothing was shown yet.
        assertEquals(0, nextWindowStart(listOf("a", "b", "c"), null, 0, 1))
    }

    @Test fun `all fit means start 0`() {
        assertEquals(0, nextWindowStart(listOf("a", "b"), "b", 1, 2))
        assertEquals(0, windowStart(listOf("a", "b", "c"), "c", 2, 3))
        assertEquals(0, nextWindowStart(emptyList(), "a", 3, 2))
        assertEquals(0, nextWindowStart(listOf("a", "b"), "a", 0, 0))
    }
}
