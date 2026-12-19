package com.bydmate.app.fork.cells.helper

import com.bydmate.app.fork.cells.stream.CellTx
import com.bydmate.app.fork.cells.stream.GB_STREAM_FID
import com.bydmate.app.fork.cells.stream.hex
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

/**
 * The DiLink 3/4 fallback of the daemon tap: subclass first, the Proxy after 10 s without a frame,
 * back and forth until a frame settles the kind; a refused Proxy is not tried again; never two
 * listeners at once.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class CellTapFallbackTest {

    private var now = 0L

    @Before fun setUp() {
        CellTapDaemon.resetForTest()
        CellTapDaemon.autoTick = false
        CellTapDaemon.clock = { now }
        CellTapDaemon.fallbackAllowed = { true } // DiLink 3/4 (Android 10/11)
    }

    @After fun tearDown() = CellTapDaemon.resetForTest()

    private fun use(device: FakeGbDevice): FakeGbDevice = device.also { d -> CellTapDaemon.deviceFactory = { d } }

    private fun isProxy(l: Any) = Proxy.isProxyClass(l.javaClass)

    @Test fun `subclass with frames stays`() {
        val device = use(FakeGbDevice())
        now = 0; CellTapDaemon.listen(true)
        device.fire(GB_STREAM_FID, hex(FRAME))

        now = 20_000; CellTapDaemon.tick()
        now = 40_000; CellTapDaemon.tick()

        assertEquals(1, device.registerCalls)
        assertEquals(0, device.unregisterCalls)
        assertTrue(device.listeners.single() is CellGbListener)
        val bits = CellTapDaemon.snapshot().listener
        assertTrue(bits and CellTx.LISTENER_LOCKED != 0)
        assertEquals(0, bits and CellTx.LISTENER_PROXY)
    }

    @Test fun `no frames switches to the proxy after 10 s`() {
        val device = use(FakeGbDevice())
        now = 0; CellTapDaemon.listen(true)

        now = 9_999; CellTapDaemon.tick()
        assertEquals(1, device.registerCalls)

        now = 10_000; CellTapDaemon.tick()
        assertEquals(2, device.registerCalls)
        assertEquals(1, device.unregisterCalls)
        assertTrue(isProxy(device.listeners.single()))
        assertEquals(listOf(GB_STREAM_FID), device.registeredIds.last())
        val s = CellTapDaemon.snapshot()
        assertTrue(s.listening)
        assertEquals(CellTx.LISTENER_PROXY, s.listener)
    }

    @Test fun `proxy without frames switches back to the subclass`() {
        val device = use(FakeGbDevice())
        now = 0; CellTapDaemon.listen(true)
        now = 10_000; CellTapDaemon.tick()

        now = 19_999; CellTapDaemon.tick()
        assertTrue(isProxy(device.listeners.single()))

        now = 20_000; CellTapDaemon.tick()
        assertEquals(3, device.registerCalls)
        assertTrue(device.listeners.single() is CellGbListener)
        assertEquals(0, CellTapDaemon.snapshot().listener)
    }

    @Test fun `first frame on the proxy settles it on a deaf-subclass firmware`() {
        val device = use(FakeGbDevice(subclassDeaf = true))
        now = 0; CellTapDaemon.listen(true)
        // The subclass hears nothing, whichever way the firmware hands the frame out.
        device.fire(GB_STREAM_FID, hex(FRAME))
        device.fireChanged(GB_STREAM_FID, hex(FRAME))
        assertEquals(0L, CellTapDaemon.snapshot().frames)

        now = 10_000; CellTapDaemon.tick()
        device.fireChanged(GB_STREAM_FID, hex(FRAME))
        now = 20_000; CellTapDaemon.tick()
        now = 40_000; CellTapDaemon.tick()

        assertEquals(2, device.registerCalls)
        assertTrue(isProxy(device.listeners.single()))
        val s = CellTapDaemon.snapshot()
        assertEquals(3278, s.cellMv[165])
        assertEquals(1L, s.frames)
        assertEquals(CellTx.LISTENER_PROXY or CellTx.LISTENER_LOCKED, s.listener)
    }

    @Test fun `a refused proxy falls back to the subclass and is not tried again`() {
        val device = use(FakeGbDevice(refuseProxy = true))
        now = 0; CellTapDaemon.listen(true)

        now = 10_000; CellTapDaemon.tick()
        assertTrue(device.listeners.single() is CellGbListener)
        val registered = device.registerCalls
        assertEquals(2, registered)
        val s = CellTapDaemon.snapshot()
        assertTrue(s.listening)
        assertEquals(CellTx.LISTENER_PROXY_REFUSED, s.listener)

        now = 20_000; CellTapDaemon.tick()
        now = 30_000; CellTapDaemon.tick()
        assertEquals(registered, device.registerCalls)
        assertTrue(device.listeners.single() is CellGbListener)
    }

    @Test fun `never two listeners at once`() {
        val device = use(FakeGbDevice())
        now = 0; CellTapDaemon.listen(true)
        for (step in 1..6) {
            now = step * 10_000L
            CellTapDaemon.snapshot() // the app keeps in touch
            CellTapDaemon.tick()
        }

        assertEquals(7, device.registerCalls)
        assertEquals(1, device.maxListeners)
        assertEquals(1, device.listeners.size)
    }

    @Test fun `a take-down during the swap leaves no listener behind`() {
        var calls = 0
        var hook: (() -> Unit)? = null
        val device = use(FakeGbDevice(onVendorCall = { calls++; hook?.invoke() }))
        now = 0; CellTapDaemon.listen(true)

        // The swap: unregister the subclass, then register the Proxy — the app lets go in between.
        val before = calls
        hook = { if (calls == before + 2) CellTapDaemon.listen(false) }
        now = 10_000; CellTapDaemon.tick()
        hook = null

        assertTrue(device.listeners.isEmpty())
        assertFalse(CellTapDaemon.snapshot().listening)
    }

    @Test fun `buffers count every stream buffer, frames only the BMS ones`() {
        val device = use(FakeGbDevice(subclassDeaf = true))
        now = 0; CellTapDaemon.listen(true)
        now = 10_000; CellTapDaemon.tick()

        device.fireChanged(GB_STREAM_FID, hex(OTHER_CAN))

        val s = CellTapDaemon.snapshot()
        assertEquals(1L, s.buffers)
        assertEquals(0L, s.frames)
    }

    @Test fun `listen off and on again keeps the settled kind`() {
        val device = use(FakeGbDevice(subclassDeaf = true))
        now = 0; CellTapDaemon.listen(true)
        now = 10_000; CellTapDaemon.tick()
        device.fireChanged(GB_STREAM_FID, hex(FRAME))
        now = 15_000; CellTapDaemon.tick()

        CellTapDaemon.listen(false)
        CellTapDaemon.listen(true)

        assertTrue(isProxy(device.listeners.single()))
    }

    @Test fun `on Android 12 the subclass is the only listener ever`() {
        CellTapDaemon.fallbackAllowed = { false }
        val device = use(FakeGbDevice(subclassDeaf = true))
        now = 0; CellTapDaemon.listen(true)
        for (step in 1..12) {
            now = step * 10_000L
            CellTapDaemon.snapshot()
            CellTapDaemon.tick()
        }

        assertEquals(1, device.registerCalls)
        assertEquals(0, device.unregisterCalls)
        assertTrue(device.listeners.single() is CellGbListener)
        assertEquals(0, CellTapDaemon.snapshot().listener)
    }

    @Test fun `at most three proxy tries per listen session, then the subclass stays`() {
        val device = use(FakeGbDevice())
        now = 0; CellTapDaemon.listen(true)
        var proxies = 0
        for (step in 1..20) {
            now = step * 10_000L
            CellTapDaemon.snapshot()
            CellTapDaemon.tick()
            if (isProxy(device.listeners.single())) proxies++
        }

        assertEquals(CellTapDaemon.MAX_PROXY_TRIES, proxies)
        assertTrue(device.listeners.single() is CellGbListener)
        assertEquals(1 + 2 * CellTapDaemon.MAX_PROXY_TRIES, device.registerCalls)
    }

    @Test fun `a fresh listen session starts from the subclass and may try the proxy again`() {
        val device = use(FakeGbDevice())
        now = 0; CellTapDaemon.listen(true)
        now = 10_000; CellTapDaemon.tick()
        assertTrue(isProxy(device.listeners.single()))

        CellTapDaemon.listen(false)
        now = 15_000; CellTapDaemon.listen(true)
        assertTrue(device.listeners.single() is CellGbListener)

        now = 25_000; CellTapDaemon.tick()
        assertTrue(isProxy(device.listeners.single()))
    }

    @Test fun `a refused proxy and a failing subclass re-register leave the daemon answering`() {
        var failSubclass = false
        val device = use(FakeGbDevice(refuseProxy = true))
        CellTapDaemon.listenerFactory = { sink -> if (failSubclass) error("no listener class") else CellGbListener(sink) }
        now = 0; CellTapDaemon.listen(true)

        failSubclass = true
        now = 10_000; CellTapDaemon.tick()

        val s = CellTapDaemon.snapshot()
        assertFalse(s.listening)
        assertEquals(CellTx.REG_FAILED, s.registration)
        assertTrue(device.listeners.isEmpty())
        // The next LISTEN of the app registers again.
        failSubclass = false
        assertEquals(CellTx.REG_OK, CellTapDaemon.listen(true).registration)
        assertTrue(device.listeners.single() is CellGbListener)
    }

    private companion object {
        /** A cell page (0x43D, sub 0, channel 2): page 0x37, three cells of 3278 mV. */
        const val FRAME = "0000043D000200045D6D37CE0CCE0CCE0C46"

        /** A stream buffer of another CAN id: counted as a buffer, not a BMS frame. */
        const val OTHER_CAN = "00000123000200045D6D010203040506070809"
    }
}
