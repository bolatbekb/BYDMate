package com.bydmate.app.fork.cells.helper

import android.os.Build
import android.os.Parcel
import android.os.SystemClock
import android.util.Log
import com.bydmate.app.fork.cells.stream.CellListenReply
import com.bydmate.app.fork.cells.stream.CellStreamAssembler
import com.bydmate.app.fork.cells.stream.CellStreamSnapshot
import com.bydmate.app.fork.cells.stream.CellTx
import com.bydmate.app.fork.cells.stream.GB_DEVICE
import com.bydmate.app.fork.cells.stream.GB_STREAM_FID
import com.bydmate.app.fork.cells.stream.writeCellSnapshot
import com.bydmate.app.fork.cells.stream.writeListenReply
import com.bydmate.app.helper.describeRootCause
import com.bydmate.app.helper.push.FID_PUSH_DEVICE_CLASSES
import com.bydmate.app.helper.push.FID_PUSH_NOT_IN_FEATURE_MAP
import com.bydmate.app.helper.push.FID_PUSH_OK
import com.bydmate.app.helper.push.confirmRegistration
import com.bydmate.app.helper.push.deviceInstance
import com.bydmate.app.helper.push.findListenerMethod
import java.lang.reflect.Method
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "CellTap"

/**
 * Daemon side of the battery check: ONE listener on the GB device (dev 1039) for the GB stream
 * fid only, feeding a [CellStreamAssembler] the app reads with [CellTx.SNAPSHOT]. Read-only towards
 * the car: getInstance, registerListener and unregisterListener are the only vendor calls.
 *
 * The app keeps the listener alive: every LISTEN and SNAPSHOT is a contact, and the watchdog takes
 * the listener off once no contact came for [CONTACT_TIMEOUT_MS] (app gone, collection switched off).
 *
 * Two kinds of listener (DiLink 3/4 fallback): the [CellGbListener] subclass first, as always; when
 * it gets no frame for [FALLBACK_AFTER_MS], the [cellProxyListener] Proxy instead, and back again
 * while neither gets one. The first frame settles the kind for the daemon's life; a Proxy the
 * firmware refuses is not tried again. Never two listeners at once: the old one goes off first.
 *
 * Safety of the battery check that works today: the fallback runs only below Android 12
 * ([fallbackAllowed]) — DiLink 5 (Leopard, Android 12) never registers anything but the subclass,
 * exactly as before. The firmware there refuses a Proxy in a way nobody pinned down, so it is not
 * even tried. Below Android 12, at most [MAX_PROXY_TRIES] Proxy registrations per listen session,
 * then the subclass stays.
 *
 * Locking rule, as FidPushRegistry: [lock] guards our own fields and nothing else; no vendor call
 * runs while it is held. The firmware dispatches events under its listener-map monitor, so a vendor
 * call under [lock] would be a lock-order inversion with a frame arriving at the same moment.
 */
@Suppress("TooManyFunctions") // the listener-kind fallback splits into lock-free vendor steps, as CellStreamTap
internal object CellTapDaemon {
    const val CONTACT_TIMEOUT_MS = 120_000L
    const val TICK_MS = 5_000L

    /** No frame on a listener this long (stream fid registered): try the other kind. */
    const val FALLBACK_AFTER_MS = 10_000L

    /** Proxy registrations per listen session (fresh LISTEN) before the subclass stays for good. */
    const val MAX_PROXY_TRIES = 3

    /** Internal rather than private so the tests can assert it is free during a vendor call. */
    internal val lock = Any()

    /** Test seams: the daemon always uses the real vendor device, the real listener and the real clock. */
    @Volatile internal var deviceFactory: (String) -> Any = ::deviceInstance
    @Volatile internal var listenerFactory: ((Int, ByteArray?) -> Unit) -> Any = ::CellGbListener
    @Volatile internal var proxyFactory: ((Int, ByteArray?) -> Unit) -> Any = ::cellProxyListener
    @Volatile internal var clock: () -> Long = SystemClock::elapsedRealtime
    @Volatile internal var autoTick: Boolean = true

    /** DiLink 3/4 only (Android 10/11): DiLink 5 (Android 12) keeps the subclass and nothing else. */
    @Volatile internal var fallbackAllowed: () -> Boolean = { Build.VERSION.SDK_INT < Build.VERSION_CODES.S }

    private val assembler = CellStreamAssembler { clock() }

    /** Stream buffers that reached a listener since the last registration, whatever their CAN id. */
    private val buffers = AtomicLong()
    private val sink: (Int, ByteArray?) -> Unit = { fid, bytes ->
        if (fid == GB_STREAM_FID && bytes != null) buffers.incrementAndGet()
        assembler.onBuffer(fid, bytes)
    }

    // All guarded by [lock].
    private var tap: GbTap? = null
    private var regCode = CellTx.REG_OFF
    private var detail = ""
    private var listeningSinceMs = 0L
    private var lastContactMs = 0L
    private var registering = false
    private var kind = ListenerKind.SUBCLASS
    /** A frame came on [kind]: it stays for the daemon's life. */
    private var kindLocked = false
    /** The firmware refused the Proxy once: subclass only from then on. */
    private var proxyRefused = false
    /** When the current listener was adopted (elapsed); the fallback counts from here. */
    private var kindSinceMs = 0L
    /** Proxy registrations since the last fresh LISTEN. */
    private var proxyTries = 0

    /** Bumped by every take-down, so a registration that finishes after one is undone, not adopted. */
    private var generation = 0
    private var watchdog: Thread? = null

    /** Binder thread, from HelperDaemon's dispatch line. Answers every code of [CellTx.RANGE]; never throws. */
    fun onTransact(code: Int, data: Parcel, reply: Parcel?): Boolean {
        runCatching {
            when (code) {
                CellTx.LISTEN -> {
                    val answer = listen(data.dataAvail() >= Int.SIZE_BYTES && data.readInt() == 1)
                    reply?.writeInt(CellTx.STATUS_OK)
                    reply?.let { writeListenReply(it, answer) }
                }
                CellTx.SNAPSHOT -> {
                    val s = snapshot()
                    reply?.writeInt(CellTx.STATUS_OK)
                    reply?.let { writeCellSnapshot(it, s) }
                }
                else -> reply?.writeInt(CellTx.STATUS_UNKNOWN_CODE)
            }
        }.onFailure { t ->
            runCatching {
                Log.w(TAG, "transact $code failed: ${describeRootCause(t)}")
                reply?.setDataPosition(0)
                reply?.setDataSize(0)
                reply?.writeInt(CellTx.STATUS_FAILED)
            }
        }
        return true
    }

    /**
     * on: one listener for the stream fid, or — when one is already there — only a contact.
     * off: the listener is taken down. Never throws: any failure is [CellTx.REG_FAILED] with its root cause.
     */
    fun listen(on: Boolean): CellListenReply = runCatching {
        if (on) return@runCatching listenOn()
        synchronized(lock) {
            lastContactMs = clock()
            takeDownLocked()
        }?.close()
        CellListenReply(CellTx.REG_OFF, "")
    }.getOrElse { CellListenReply(CellTx.REG_FAILED, describeRootCause(it)) }

    /** The assembler's state with the listening flags; a contact too. */
    fun snapshot(): CellStreamSnapshot {
        val (state, bits) = synchronized(lock) {
            lastContactMs = clock()
            Triple(tap != null, regCode, listeningSinceMs) to listenerBitsLocked()
        }
        val (on, code, since) = state
        return assembler.snapshot(on, code, since).copy(listener = bits, buffers = buffers.get())
    }

    private fun listenerBitsLocked(): Int =
        (if (kind == ListenerKind.PROXY) CellTx.LISTENER_PROXY else 0) or
            (if (proxyRefused) CellTx.LISTENER_PROXY_REFUSED else 0) or
            (if (kindLocked) CellTx.LISTENER_LOCKED else 0)

    /**
     * Watchdog step: no app contact for over [CONTACT_TIMEOUT_MS] takes the listener off; otherwise
     * the listener-kind fallback gets its turn. Never throws.
     */
    internal fun tick() {
        runCatching {
            val expired = synchronized(lock) {
                if (tap == null || clock() - lastContactMs <= CONTACT_TIMEOUT_MS) null else takeDownLocked()
            }
            if (expired != null) {
                Log.i(TAG, "no app contact for ${CONTACT_TIMEOUT_MS / 1000} s -> unregister")
                expired.close()
                return@runCatching
            }
            fallbackStep()
        }
    }

    /**
     * The first frame settles the listener kind; no frame for [FALLBACK_AFTER_MS] swaps it (subclass
     * <-> Proxy, Proxy only while not refused). The old listener goes off before the new one comes:
     * never two. Vendor calls with [lock] free; a take-down meanwhile undoes the new listener.
     */
    internal fun fallbackStep() {
        val plan = synchronized(lock) {
            if (!fallbackAllowed()) return // DiLink 5: the subclass and nothing else
            if (tap == null || registering || kindLocked) return
            if (assembler.frameCount() > 0) {
                kindLocked = true
                Log.i(TAG, "frames on the ${kind.name.lowercase()} listener -> kept")
                return
            }
            if (clock() - kindSinceMs < FALLBACK_AFTER_MS) return
            val next = when {
                kind == ListenerKind.PROXY -> ListenerKind.SUBCLASS
                proxyRefused || proxyTries >= MAX_PROXY_TRIES -> return
                else -> ListenerKind.PROXY
            }
            if (next == ListenerKind.PROXY) proxyTries++
            registering = true
            val old = takeDownLocked()
            SwapPlan(old, next, generation)
        }
        Log.i(TAG, "no frame for ${FALLBACK_AFTER_MS / 1000} s -> ${plan.next.name.lowercase()} listener")
        plan.old?.close()
        val (used, opened) = openKind(plan.next)
        val orphan = adopt(plan.generation, used, opened)
        orphan?.close()
    }

    private class SwapPlan(val old: GbTap?, val next: ListenerKind, val generation: Int)

    /**
     * Registers a listener of kind [k]. A refused Proxy (nothing registered) is remembered and the
     * subclass registered in its place. Vendor calls only: never with [lock] held.
     */
    private fun openKind(k: ListenerKind): Pair<ListenerKind, GbTap.Opened> {
        val opened = GbTap.open(deviceFactory, factoryFor(k), sink)
        if (k != ListenerKind.PROXY || opened.tap != null) return k to opened
        Log.i(TAG, "proxy listener refused: ${opened.reply.registration} ${opened.reply.detail}")
        synchronized(lock) { proxyRefused = true }
        return ListenerKind.SUBCLASS to GbTap.open(deviceFactory, factoryFor(ListenerKind.SUBCLASS), sink)
    }

    private fun factoryFor(k: ListenerKind) = when (k) {
        ListenerKind.SUBCLASS -> listenerFactory
        ListenerKind.PROXY -> proxyFactory
    }

    /** Takes [opened] as the live listener, unless a take-down came meanwhile: then hands it back to undo. */
    private fun adopt(gen: Int, used: ListenerKind, opened: GbTap.Opened): GbTap? = synchronized(lock) {
        registering = false
        if (gen != generation) return@synchronized opened.tap
        tap = opened.tap
        regCode = opened.reply.registration
        detail = opened.reply.detail
        kind = used
        val now = clock()
        listeningSinceMs = if (opened.tap != null) now else 0L
        kindSinceMs = now
        if (opened.tap != null) startWatchdogLocked()
        null
    }

    internal fun resetForTest() {
        val taken = synchronized(lock) {
            watchdog?.interrupt()
            watchdog = null
            registering = false
            lastContactMs = 0L
            takeDownLocked()
        }
        taken?.close()
        assembler.reset()
        buffers.set(0)
        synchronized(lock) {
            kind = ListenerKind.SUBCLASS
            kindLocked = false
            proxyRefused = false
            kindSinceMs = 0L
            proxyTries = 0
        }
        deviceFactory = ::deviceInstance
        listenerFactory = ::CellGbListener
        proxyFactory = ::cellProxyListener
        fallbackAllowed = { Build.VERSION.SDK_INT < Build.VERSION_CODES.S }
        clock = SystemClock::elapsedRealtime
        autoTick = true
    }

    private fun listenOn(): CellListenReply {
        val gen = synchronized(lock) {
            lastContactMs = clock()
            // A second caller while the first one registers gets the in-flight answer, not a second listener.
            if (registering) return CellListenReply(CellTx.REG_SENT, "registering")
            if (tap != null) {
                startWatchdogLocked()
                return CellListenReply(regCode, detail)
            }
            registering = true
            // Before the listener exists, so no frame of the new registration is lost.
            assembler.reset()
            buffers.set(0)
            proxyTries = 0
            // A kind not settled by a frame starts over from the subclass, the path that works on DiLink 5.
            if (!kindLocked) kind = ListenerKind.SUBCLASS
            generation to kind
        }
        val (used, opened) = openKind(gen.second)
        val orphan = adopt(gen.first, used, opened)
        Log.i(TAG, "listen dev=$GB_DEVICE ${used.name.lowercase()} -> ${opened.reply.registration} ${opened.reply.detail}")
        if (orphan == null) return opened.reply
        // Taken down while we were registering: undo instead of leaving a listener nobody owns.
        orphan.close()
        return CellListenReply(CellTx.REG_OFF, "")
    }

    /** Clears our state and hands back the listener to undo with [GbTap.close] once [lock] is released. */
    private fun takeDownLocked(): GbTap? {
        generation++
        val taken = tap
        tap = null
        regCode = CellTx.REG_OFF
        detail = ""
        listeningSinceMs = 0L
        return taken
    }

    /** One watchdog per live listener; the thread ends on its own once the listener is gone. */
    private fun startWatchdogLocked() {
        if (!autoTick || watchdog != null) return
        val thread = Thread({
            runCatching { watchLoop() }
            synchronized(lock) { if (watchdog === Thread.currentThread()) watchdog = null }
        }, "cells-watchdog")
        thread.isDaemon = true
        watchdog = thread
        thread.start()
    }

    private fun watchLoop() {
        while (true) {
            Thread.sleep(TICK_MS)
            tick()
            // Deciding to end and clearing the field under one lock: a listener adopted after this
            // check finds no watchdog and starts its own.
            synchronized(lock) {
                if (tap == null && !registering) {
                    watchdog = null
                    return
                }
            }
        }
    }
}

/** The two listeners of the GB stream: the firmware base-class subclass, and the fallback Proxy. */
internal enum class ListenerKind { SUBCLASS, PROXY }

/** One live listener on the GB device. Built and undone with no lock of ours held. */
private class GbTap(private val device: Any, private val listener: Any, private val unregister: Method) {

    /** unregisterListener; a failure is logged, never thrown. */
    fun close() {
        runCatching { unregister.invoke(device, listener) }
            .onFailure { t -> runCatching { Log.w(TAG, "unregister failed: ${describeRootCause(t)}") } }
    }

    class Opened(val tap: GbTap?, val reply: CellListenReply)

    companion object {
        /**
         * getInstance, registerListener for the stream fid only, then the listener-map readback.
         * Vendor calls: never with [CellTapDaemon.lock] held. A null tap leaves nothing to undo.
         */
        fun open(
            devices: (String) -> Any,
            listeners: ((Int, ByteArray?) -> Unit) -> Any,
            sink: (Int, ByteArray?) -> Unit,
        ): Opened {
            val (tap, register) = runCatching {
                val device = devices(FID_PUSH_DEVICE_CLASSES.getValue(GB_DEVICE))
                val listener = listeners(sink)
                GbTap(device, listener, findListenerMethod(device, listener, "unregisterListener", withFeatureIds = false)) to
                    findListenerMethod(device, listener, "registerListener", withFeatureIds = true)
            }.getOrElse { return failed(it) }
            val outcome = runCatching {
                register.invoke(tap.device, tap.listener, intArrayOf(GB_STREAM_FID))
                confirmRegistration(tap.device, GB_STREAM_FID)
            }.getOrElse {
                // Whatever the firmware kept of a register call that threw goes back off.
                tap.close()
                return failed(it)
            }
            return when (outcome) {
                FID_PUSH_OK -> Opened(tap, CellListenReply(CellTx.REG_OK, outcome))
                // The framework registered nothing (checkDeviceFeatures refused the fid): nothing to undo.
                FID_PUSH_NOT_IN_FEATURE_MAP -> Opened(null, CellListenReply(CellTx.REG_NOT_IN_MAP, outcome))
                else -> Opened(tap, CellListenReply(CellTx.REG_SENT, outcome))
            }
        }

        private fun failed(t: Throwable) = Opened(null, CellListenReply(CellTx.REG_FAILED, describeRootCause(t)))
    }
}
