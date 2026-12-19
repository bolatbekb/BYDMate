package com.bydmate.app.fork.cells.helper

import android.hardware.IBYDAutoListener
import android.hardware.bydauto.BYDAutoEventValue
import com.bydmate.app.fork.cells.stream.GB_STREAM_FID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The fallback Proxy: both callbacks of IBYDAutoListener reach the sink, nothing ever throws. */
class CellProxyListenerTest {

    private val got = mutableListOf<Pair<Int, ByteArray?>>()
    private val listener = cellProxyListener { fid, bytes -> got += fid to bytes } as IBYDAutoListener
    private val bytes = byteArrayOf(0, 0, 4, 0x3D, 0, 2)

    @Test fun `onDataChanged of the stream delivers its buffer`() {
        listener.onDataChanged(FakeEvent(GB_STREAM_FID, bytes, 1039))

        assertEquals(1, got.size)
        assertEquals(GB_STREAM_FID, got[0].first)
        assertArrayEquals(bytes, got[0].second)
    }

    @Test fun `onDataChanged of another fid is ignored`() {
        listener.onDataChanged(FakeEvent(0x99000020.toInt(), bytes, 1039))

        assertTrue(got.isEmpty())
    }

    @Test fun `onDataEventChanged delivers fid and buffer`() {
        listener.onDataEventChanged(GB_STREAM_FID, BYDAutoEventValue().apply { bufferDataValue = bytes })

        assertEquals(GB_STREAM_FID, got.single().first)
        assertArrayEquals(bytes, got.single().second)
    }

    @Test fun `null arguments and a throwing sink never escape`() {
        val throwing = cellProxyListener { _, _ -> error("sink failed") } as IBYDAutoListener

        throwing.onDataChanged(null)
        throwing.onDataEventChanged(GB_STREAM_FID, null)
        throwing.onDataChanged(FakeEvent(GB_STREAM_FID, bytes, 1039))
        throwing.onError(-1, null)
    }

    @Test fun `object methods use identity`() {
        val other = cellProxyListener { _, _ -> } as IBYDAutoListener

        assertTrue(listener == listener)
        assertFalse(listener == other)
        assertEquals(System.identityHashCode(listener), listener.hashCode())
        assertTrue(listener.toString().startsWith("CellProxyListener@"))
    }

    @Test fun `unknown methods answer the zero of their type`() {
        assertEquals(false, zeroOf(java.lang.Boolean.TYPE))
        assertEquals(0, zeroOf(java.lang.Integer.TYPE))
        assertEquals(0L, zeroOf(java.lang.Long.TYPE))
        assertEquals(0.0, zeroOf(java.lang.Double.TYPE))
        assertNull(zeroOf(Void.TYPE))
        assertNull(zeroOf(String::class.java))
    }
}
