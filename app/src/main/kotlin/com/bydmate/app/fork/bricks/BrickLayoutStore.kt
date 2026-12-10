package com.bydmate.app.fork.bricks

import android.content.SharedPreferences
import com.bydmate.bricks.BrickLayout
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickPage
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.LayoutJson
import com.bydmate.bricks.PageTemplate
import com.bydmate.bricks.Pages
import com.bydmate.bricks.PageTemplates
import com.bydmate.bricks.Templates
import org.json.JSONObject

/** fork (bricks): the home layout in its own prefs file. Reading never writes. */
class BrickLayoutStore(private val prefs: SharedPreferences) {

    /**
     * Unreadable or missing JSON gives the template for the current car type; the raw text is left alone. A requested
     * front brick ([requestFrontTile]) is put first, in memory, until the owner's first save.
     */
    fun load(isPhev: Boolean): BrickLayout {
        val layout = LayoutJson.decode(
            prefs.getString(KEY_LAYOUT, null),
            BrickTypes.ALL.map { it.id }.toSet(),
        ) { typeId -> BrickTypes.byId(typeId)?.designs?.map { it.id }?.toSet().orEmpty() }
            ?: Templates.default(isPhev)
        val front = frontTile() ?: return layout
        return Pages.withFrontTile(layout, front.first, front.second)
    }

    /** The editor's write; it ends a front brick request: from now on the saved layout is the owner's. */
    fun save(layout: BrickLayout) {
        prefs.edit().putString(KEY_LAYOUT, LayoutJson.encode(layout)).remove(KEY_FRONT_TILE).apply()
    }

    /**
     * A retired home screen's brick (owner 2026-12-10, [RetiredHomes]): shown first, on a page of its own, over
     * whatever layout loads (the template still follows the car type) until the owner saves one.
     */
    fun requestFrontTile(typeId: String, extra: Map<String, String>) {
        val json = JSONObject().put(FRONT_TYPE, typeId).put(FRONT_EXTRA, JSONObject(extra))
        prefs.edit().putString(KEY_FRONT_TILE, json.toString()).apply()
    }

    /** The requested front brick: its type and settings; null when none, unreadable or of an unknown type. */
    private fun frontTile(): Pair<String, Map<String, String>>? {
        val raw = prefs.getString(KEY_FRONT_TILE, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            val type = json.getString(FRONT_TYPE).takeIf { BrickTypes.byId(it) != null } ?: return null
            val extraJson = json.optJSONObject(FRONT_EXTRA)
            val extra = extraJson?.keys()?.asSequence()?.associateWith { extraJson.getString(it) }.orEmpty()
            type to extra
        }.getOrNull()
    }

    /** The owner's page templates ([PageTemplates]); none when missing or unreadable (the raw text is left alone). */
    fun loadTemplates(): List<PageTemplate> =
        PageTemplates.decode(
            prefs.getString(KEY_TEMPLATES, null),
            BrickTypes.ALL.map { it.id }.toSet(),
        ) { typeId -> BrickTypes.byId(typeId)?.designs?.map { it.id }?.toSet().orEmpty() }

    /** Written at once (not with «Готово»): a template is the owner's, apart from the edit session. */
    fun saveTemplates(list: List<PageTemplate>) {
        prefs.edit().putString(KEY_TEMPLATES, PageTemplates.encode(list)).apply()
    }

    companion object {
        const val PREFS_NAME = "bydmate_bricks"
        const val KEY_LAYOUT = "layout_json"

        /** Beside the layout, in the same prefs file, so the backup (it copies the whole file) carries them. */
        const val KEY_TEMPLATES = "page_templates_json"

        /** A retired home's brick to show first until the owner's first save ([requestFrontTile]). */
        const val KEY_FRONT_TILE = "front_tile_json"
        private const val FRONT_TYPE = "type"
        private const val FRONT_EXTRA = "extra"
    }
}

fun visibleBricks(page: BrickPage, isPhev: Boolean): List<BrickInstance> =
    page.bricks.filter { isPhev || BrickTypes.byId(it.typeId)?.phevOnly != true }
