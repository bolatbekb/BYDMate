package com.bydmate.app.fork.bricks

import android.content.SharedPreferences
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickLayout
import com.bydmate.bricks.BrickPage
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.CellRect
import com.bydmate.bricks.LayoutJson
import com.bydmate.bricks.STANDARD_DESIGN
import com.bydmate.bricks.Templates
import com.bydmate.bricks.VIEW_GRAPH15
import com.bydmate.bricks.VIEW_NUMBER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePrefs : SharedPreferences {
    val map = HashMap<String, String>()

    override fun getString(key: String?, defValue: String?): String? = map[key] ?: defValue

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val pending = HashMap<String, String>()
        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            pending[key!!] = value!!
            return this
        }
        override fun apply() { map.putAll(pending) }
        override fun commit(): Boolean { map.putAll(pending); return true }
        override fun putStringSet(k: String?, v: MutableSet<String>?) = unsupported()
        override fun putInt(k: String?, v: Int) = unsupported()
        override fun putLong(k: String?, v: Long) = unsupported()
        override fun putFloat(k: String?, v: Float) = unsupported()
        override fun putBoolean(k: String?, v: Boolean) = unsupported()
        override fun remove(k: String?) = unsupported()
        override fun clear() = unsupported()
    }

    override fun getAll(): MutableMap<String, *> = unsupported()
    override fun getStringSet(k: String?, d: MutableSet<String>?) = unsupported()
    override fun getInt(k: String?, d: Int) = unsupported()
    override fun getLong(k: String?, d: Long) = unsupported()
    override fun getFloat(k: String?, d: Float) = unsupported()
    override fun getBoolean(k: String?, d: Boolean) = unsupported()
    override fun contains(k: String?) = unsupported()
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = unsupported()
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = unsupported()
}

private fun unsupported(): Nothing = throw UnsupportedOperationException()

class BrickLayoutStoreTest {
    private fun brick(id: String, type: String, settings: BrickSettings = BrickSettings()) =
        BrickInstance(id, type, STANDARD_DESIGN, CellRect(0, 0, 3, 2), settings)

    @Test fun emptyPrefsGiveTemplateAndWriteNothing() {
        val prefs = FakePrefs()
        assertEquals(Templates.default(false), BrickLayoutStore(prefs).load(false))
        assertTrue(prefs.map.isEmpty())
    }

    @Test fun corruptJsonKeptAndTemplateShown() {
        val prefs = FakePrefs()
        prefs.map[BrickLayoutStore.KEY_LAYOUT] = "{oops"
        assertEquals(Templates.default(true), BrickLayoutStore(prefs).load(true))
        assertEquals("{oops", prefs.map[BrickLayoutStore.KEY_LAYOUT])
    }

    @Test fun v1SavedLayoutLoadsSnappedAndUntouched() {
        val v1 = LayoutJson.encode(BrickLayout(1, listOf(BrickPage("page-1", listOf(
            Triple("t-battery", "battery", CellRect(0, 0, 4, 3)), Triple("t-climate", "climate", CellRect(4, 0, 4, 3)),
            Triple("t-trip", "trip", CellRect(8, 0, 4, 3)), Triple("t-player", "player", CellRect(0, 3, 6, 3)),
            Triple("t-single", "single", CellRect(6, 3, 3, 3)), Triple("t-buttons", "buttons", CellRect(9, 3, 3, 3)),
        ).map { BrickInstance(it.first, it.second, STANDARD_DESIGN, it.third) }))))
        val prefs = FakePrefs()
        prefs.map[BrickLayoutStore.KEY_LAYOUT] = v1
        val loaded = BrickLayoutStore(prefs).load(false)
        assertEquals(listOf(
            CellRect(0, 0, 4, 3), CellRect(4, 0, 4, 3), CellRect(8, 0, 4, 3),
            CellRect(0, 3, 4, 3), CellRect(6, 3, 3, 3), CellRect(9, 3, 3, 3),
        ), loaded.pages[0].bricks.map { it.rect })
        assertEquals(v1, prefs.map[BrickLayoutStore.KEY_LAYOUT])
    }

    @Test fun savedLayoutLoads() {
        val prefs = FakePrefs()
        val store = BrickLayoutStore(prefs)
        val layout = Templates.default(false)
        store.save(layout)
        assertEquals(layout, store.load(false))
    }

    @Test fun phevBrickHiddenOnEv() {
        val phev = brick("p1", BrickTypes.PHEV)
        val bat = brick("b1", BrickTypes.BATTERY)
        val page = BrickPage("pg", listOf(phev, bat))
        assertEquals(listOf(bat), visibleBricks(page, false))
        assertEquals(listOf(phev, bat), visibleBricks(page, true))
    }
}
