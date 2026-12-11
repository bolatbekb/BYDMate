package com.bydmate.app.fork.navtile

import android.hardware.display.VirtualDisplay
import android.os.Parcel
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import android.view.Surface
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

/**
 * fork: the navigator map tile's part of the helper (spec 2026-12-08, stage 2). It acts only on the virtual display
 * named [NAME] that this helper made (never the cluster's): sets or clears its surface (cleared = the navigator keeps
 * running but draws nothing while the tile is away), injects the tile's touches into it, and releases it when the
 * app dies — the system then moves the navigator back to the main screen.
 */
internal object NavTileDaemon {
    /** Mirrors `com.bydmate.bricks.NavMap.VD_NAME` (the daemon keeps no dependency on the app's modules). */
    const val NAME = "BYDMateNavTile"

    /** The helper's own displays (HelperDaemon's map), set once at start. */
    @Volatile var displays: ConcurrentHashMap<Int, VirtualDisplay>? = null

    private const val INJECT_ASYNC = 0
    private val inject: Pair<Any, Method>? by lazy {
        runCatching {
            val im = Class.forName("android.hardware.input.InputManager").getMethod("getInstance").invoke(null)
            im to im.javaClass.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
        }.getOrNull()
    }
    private val setDisplayId: Method? by lazy {
        runCatching { MotionEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType) }.getOrNull()
    }

    private fun ours(id: Int): VirtualDisplay? = displays?.get(id)?.takeIf { it.display?.name == NAME }

    /** Request: [int displayId, int hasSurface, Surface?]. Reply: [int status (0 = ok, -1 = not ours/failed), int 0]. */
    fun setSurface(data: Parcel, reply: Parcel?): Boolean {
        val ok = runCatching {
            val id = data.readInt()
            val surface = if (data.readInt() == 1) Surface.CREATOR.createFromParcel(data) else null
            val vd = ours(id) ?: return@runCatching false
            vd.surface = surface
            true
        }.getOrDefault(false)
        reply?.writeInt(if (ok) 0 else -1)
        reply?.writeInt(0)
        return true
    }

    /** One-way. Request: [int displayId, MotionEvent]. Injected only into our display, as a touchscreen event. */
    fun touch(data: Parcel): Boolean {
        runCatching {
            val id = data.readInt()
            val ev = MotionEvent.CREATOR.createFromParcel(data)
            try {
                if (ours(id) != null) injectInto(ev, id)
            } finally {
                ev.recycle()
            }
        }
        return true
    }

    private fun injectInto(ev: MotionEvent, displayId: Int) {
        val (im, method) = inject ?: return
        val setId = setDisplayId ?: return
        ev.source = InputDevice.SOURCE_TOUCHSCREEN
        setId.invoke(ev, displayId)
        // the app's times are its uptime too (one clock), but a stale event is dropped by input: keep it fresh
        if (SystemClock.uptimeMillis() - ev.eventTime > STALE_MS) return
        method.invoke(im, ev, INJECT_ASYNC)
    }

    /** The app died: our display is released, so the system moves the navigator back to the main screen. */
    fun onClientDied() {
        val map = displays ?: return
        for ((id, vd) in map) {
            if (vd.display?.name != NAME) continue
            runCatching { vd.release() }
            map.remove(id)
            println("NAVTILE display $id released: client died")
        }
    }

    private const val STALE_MS = 2_000L
}
