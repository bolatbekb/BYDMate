package com.bydmate.app.fork.cells.helper

import android.hardware.IBYDAutoEvent
import android.hardware.IBYDAutoListener
import android.hardware.bydauto.BYDAutoEventValue
import android.util.Log
import com.bydmate.app.fork.cells.stream.GB_STREAM_FID
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy

private const val TAG = "CellTap"

/**
 * The GB stream listener of the fallback: a dynamic Proxy over IBYDAutoListener that takes BOTH
 * callbacks of the interface — onDataEventChanged (fid, value.bufferDataValue) and onDataChanged
 * (event.getBufferData()). The subclass [CellGbListener] only sees onDataEventChanged, because
 * onDataChanged is final in AbsBYDAutoGBListener; on DiLink 3/4 that final method seems not to
 * forward the stream buffers, so the subclass registers fine and never gets a frame. A third-party
 * app reads the cells on DiLink 3 with exactly this kind of listener.
 *
 * Used below Android 12 only ([CellTapDaemon.fallbackAllowed]); a Proxy the firmware refuses sends
 * [CellTapDaemon] back to the subclass.
 * Runs on a vendor binder thread under the firmware's listener-map monitor: hands the buffer to
 * [sink] and returns; nothing escapes into the vendor stack.
 */
internal fun cellProxyListener(sink: (Int, ByteArray?) -> Unit): Any {
    val iface = IBYDAutoListener::class.java
    // Our own class loader, as the app known to work on DiLink 3 does; it sees the framework interface through its parent.
    return Proxy.newProxyInstance(CellProxyHandler::class.java.classLoader, arrayOf(iface), CellProxyHandler(sink))
}

internal class CellProxyHandler(private val sink: (Int, ByteArray?) -> Unit) : InvocationHandler {

    override fun invoke(proxy: Any, method: Method, args: Array<out Any?>?): Any? = when (method.name) {
        "onDataEventChanged" -> {
            runCatching { onEvent(args) }
            null
        }
        "onDataChanged" -> {
            runCatching { onChanged(args?.getOrNull(0)) }
            null
        }
        "onError" -> {
            runCatching { Log.w(TAG, "GB proxy listener error code=${args?.getOrNull(0)} msg=${args?.getOrNull(1) ?: "-"}") }
            null
        }
        // Object methods: the firmware keys its listener map by the listener, so identity semantics.
        "hashCode" -> System.identityHashCode(proxy)
        "equals" -> proxy === args?.getOrNull(0)
        "toString" -> "CellProxyListener@" + Integer.toHexString(System.identityHashCode(proxy))
        // A method this firmware's interface has and the stubs do not: answer its type's zero, never null for a primitive.
        else -> zeroOf(method.returnType)
    }

    private fun onEvent(args: Array<out Any?>?) {
        val fid = args?.getOrNull(0) as? Int ?: return
        val value = args.getOrNull(1) as? BYDAutoEventValue
        sink(fid, value?.bufferDataValue)
    }

    private fun onChanged(arg: Any?) {
        val event = arg as? IBYDAutoEvent ?: return
        if (event.eventType != GB_STREAM_FID) return
        sink(GB_STREAM_FID, event.bufferData)
    }
}

/** The zero of a return type: false, 0, 0L... for primitives, null for objects and void. */
internal fun zeroOf(type: Class<*>): Any? = when (type) {
    java.lang.Boolean.TYPE -> false
    java.lang.Integer.TYPE -> 0
    java.lang.Long.TYPE -> 0L
    java.lang.Short.TYPE -> 0.toShort()
    java.lang.Byte.TYPE -> 0.toByte()
    java.lang.Character.TYPE -> 0.toChar()
    java.lang.Float.TYPE -> 0f
    java.lang.Double.TYPE -> 0.0
    else -> null
}
