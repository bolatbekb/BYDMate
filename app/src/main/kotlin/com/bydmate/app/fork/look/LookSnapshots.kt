package com.bydmate.app.fork.look

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

// fork: named snapshots of «Моя панель» and «Внешний вид» — save the current look, bring it back with one tap.

/** One saved look: the prefs files of [LookSnapshots.FILES], each key with its type. */
data class LookSnapshot(val id: Long, val name: String, val createdAt: Long, val files: Map<String, JSONObject>)

object LookSnapshots {
    const val PREFS = "bydmate_look_snapshots"
    private const val KEY = "snapshots"
    const val MAX = 10

    /** The home layout and its settings, the theme and the colour scheme, «Оформление». */
    val FILES = listOf("bydmate_bricks", "bydmate_skin", "bydmate_home")

    fun list(context: Context): List<LookSnapshot> = decode(prefs(context).getString(KEY, null))

    /** Saves the current look as [name] (newest first); the oldest goes once there are [MAX]. */
    fun save(context: Context, name: String, now: Long = System.currentTimeMillis()): LookSnapshot {
        val files = FILES.associateWith { encodePrefs(context.getSharedPreferences(it, Context.MODE_PRIVATE)) }
        val snap = LookSnapshot(now, name.trim().take(NAME_MAX), now, files)
        write(context, (listOf(snap) + list(context)).take(MAX))
        return snap
    }

    fun delete(context: Context, id: Long) = write(context, list(context).filterNot { it.id == id })

    /** Puts [id]'s files back as they were (keys absent from the snapshot are removed). False when it is gone. */
    fun restore(context: Context, id: Long): Boolean {
        val snap = list(context).firstOrNull { it.id == id } ?: return false
        snap.files.forEach { (file, values) ->
            val editor = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear()
            decodePrefs(values, editor)
            editor.commit()
        }
        return true
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun write(context: Context, snaps: List<LookSnapshot>) {
        prefs(context).edit().putString(KEY, encode(snaps)).commit()
    }

    internal fun encode(snaps: List<LookSnapshot>): String = JSONArray().apply {
        snaps.forEach { s ->
            put(JSONObject().put("id", s.id).put("name", s.name).put("created", s.createdAt)
                .put("files", JSONObject().apply { s.files.forEach { (f, v) -> put(f, v) } }))
        }
    }.toString()

    internal fun decode(text: String?): List<LookSnapshot> = runCatching {
        val arr = JSONArray(text ?: return emptyList())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val f = o.getJSONObject("files")
            LookSnapshot(o.getLong("id"), o.getString("name"), o.getLong("created"),
                f.keys().asSequence().associateWith { f.getJSONObject(it) })
        }
    }.getOrDefault(emptyList())

    /** Each value as `{"t": type, "v": value}` so it comes back with the same type. */
    internal fun encodePrefs(p: SharedPreferences): JSONObject = JSONObject().apply {
        p.all.forEach { (k, v) ->
            val e = when (v) {
                is Boolean -> JSONObject().put("t", "b").put("v", v)
                is Int -> JSONObject().put("t", "i").put("v", v)
                is Long -> JSONObject().put("t", "l").put("v", v)
                is Float -> JSONObject().put("t", "f").put("v", v.toDouble())
                is String -> JSONObject().put("t", "s").put("v", v)
                is Set<*> -> JSONObject().put("t", "ss").put("v", JSONArray(v.map { it.toString() }))
                else -> null
            }
            if (e != null) put(k, e)
        }
    }

    internal fun decodePrefs(values: JSONObject, editor: SharedPreferences.Editor) {
        values.keys().forEach { k ->
            val e = values.optJSONObject(k) ?: return@forEach
            when (e.optString("t")) {
                "b" -> editor.putBoolean(k, e.getBoolean("v"))
                "i" -> editor.putInt(k, e.getInt("v"))
                "l" -> editor.putLong(k, e.getLong("v"))
                "f" -> editor.putFloat(k, e.getDouble("v").toFloat())
                "s" -> editor.putString(k, e.getString("v"))
                "ss" -> editor.putStringSet(k, e.getJSONArray("v").let { a -> (0 until a.length()).map(a::getString).toSet() })
            }
        }
    }

    private const val NAME_MAX = 40
}
