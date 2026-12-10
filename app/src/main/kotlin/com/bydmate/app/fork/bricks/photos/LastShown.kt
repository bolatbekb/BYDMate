package com.bydmate.app.fork.bricks.photos

import java.util.concurrent.ConcurrentHashMap

/**
 * fork: what each photo slider showed last in this process, by brick id (owner 2026-12-10, the open lag): a reopened
 * «Моя панель» starts from it instead of an empty card and a fade. Kept only for the same [K] (the folder's listing and
 * the card size, say): another source starts afresh. In memory only; safe from any thread.
 */
internal class LastShown<K : Any, V : Any> {
    private class Entry<K, V>(val key: K, val value: V)

    private val entries = ConcurrentHashMap<String, Entry<K, V>>()

    fun get(id: String, key: K): V? = entries[id]?.takeIf { it.key == key }?.value

    fun put(id: String, key: K, value: V) {
        entries[id] = Entry(key, value)
    }
}
