package com.bydmate.app.fork.bricks

import android.content.SharedPreferences
import com.bydmate.bricks.BrickLayout
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickPage
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.LayoutJson
import com.bydmate.bricks.PageTemplate
import com.bydmate.bricks.PageTemplates
import com.bydmate.bricks.Templates

/** fork (bricks): the home layout in its own prefs file. Reading never writes. */
class BrickLayoutStore(private val prefs: SharedPreferences) {

    /** Unreadable or missing JSON gives the template for the current car type; the raw text is left alone. */
    fun load(isPhev: Boolean): BrickLayout =
        LayoutJson.decode(
            prefs.getString(KEY_LAYOUT, null),
            BrickTypes.ALL.map { it.id }.toSet(),
        ) { typeId -> BrickTypes.byId(typeId)?.designs?.map { it.id }?.toSet().orEmpty() }
            ?: Templates.default(isPhev)

    /** The only write; called by the editor. */
    fun save(layout: BrickLayout) {
        prefs.edit().putString(KEY_LAYOUT, LayoutJson.encode(layout)).apply()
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
    }
}

fun visibleBricks(page: BrickPage, isPhev: Boolean): List<BrickInstance> =
    page.bricks.filter { isPhev || BrickTypes.byId(it.typeId)?.phevOnly != true }
