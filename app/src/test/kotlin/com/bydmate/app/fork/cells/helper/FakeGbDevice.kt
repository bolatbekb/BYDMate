package com.bydmate.app.fork.cells.helper

import android.hardware.IBYDAutoEvent
import android.hardware.IBYDAutoListener
import android.hardware.bydauto.BYDAutoEventValue
import com.bydmate.app.fork.cells.stream.GB_STREAM_FID

/**
 * Stands in for BYDAutoGBDevice: the two listener methods the tap finds by reflection, and the
 * private listener map confirmRegistration reads back. [onVendorCall] runs at the start of each.
 */
internal class FakeGbDevice(
    private val known: Set<Int> = setOf(GB_STREAM_FID),
    private val onVendorCall: () -> Unit = {},
    /** DiLink 5 refusing a dynamic Proxy listener: registerListener throws for one. */
    private val refuseProxy: Boolean = false,
    /** DiLink 3/4 as suspected: the base-class subclass never gets the stream's onDataEventChanged. */
    private val subclassDeaf: Boolean = false,
) {
    private val mIBYDAutoListenerMap = FakeListenerMap()
    val listeners = mutableListOf<IBYDAutoListener>()
    val registeredIds = mutableListOf<List<Int>>()
    var registerCalls = 0
    var unregisterCalls = 0

    fun registerListener(listener: IBYDAutoListener, featureIds: IntArray) {
        onVendorCall()
        if (refuseProxy && java.lang.reflect.Proxy.isProxyClass(listener.javaClass)) {
            throw SecurityException("listener must extend AbsBYDAutoGBListener")
        }
        registerCalls++
        registeredIds += featureIds.toList()
        listeners += listener
        maxListeners = maxOf(maxListeners, listeners.size)
        featureIds.filterTo(mIBYDAutoListenerMap.ids) { it in known }
    }

    fun unregisterListener(listener: IBYDAutoListener) {
        onVendorCall()
        unregisterCalls++
        listeners -= listener
    }

    /** Most listeners registered at any one moment. */
    var maxListeners = 0
        private set

    /** One vendor event with a byte buffer, as AbsBYDAutoDevice would dispatch it. */
    fun fire(fid: Int, bytes: ByteArray?) {
        listeners.toList().forEach {
            if (subclassDeaf && !java.lang.reflect.Proxy.isProxyClass(it.javaClass)) return@forEach
            it.onDataEventChanged(fid, BYDAutoEventValue().apply { bufferDataValue = bytes })
        }
    }

    /** The same event through onDataChanged only, the way a DiLink 3/4 firmware seems to hand the stream out. */
    fun fireChanged(fid: Int, bytes: ByteArray?, deviceType: Int = 1039) {
        val event = FakeEvent(fid, bytes, deviceType)
        listeners.toList().forEach { it.onDataChanged(event) }
    }
}

internal class FakeListenerMap {
    val ids = mutableSetOf<Int>()
    fun containsId(id: Int): Boolean = id in ids
}

internal class FakeEvent(private val fid: Int, private val bytes: ByteArray?, private val device: Int) : IBYDAutoEvent {
    override fun getBufferData(): ByteArray? = bytes
    override fun getData(): Any? = null
    override fun getDeviceType(): Int = device
    override fun getDoubleValue(): Double = 0.0
    override fun getEventType(): Int = fid
    override fun getValue(): Int = 0
    override fun setData(obj: Any?) = Unit
}
